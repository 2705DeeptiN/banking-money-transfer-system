package com.banking.auth.service;

import com.banking.auth.dto.*;
import com.banking.security.TokenService;
import com.banking.user.entity.User;
import com.banking.user.repository.UserRepository;
import java.sql.SQLException;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import static com.banking.auth.service.AuthException.Reason.*;

@Service
public class AuthService {
    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final TokenService tokens;
    private final String dummyHash;

    public AuthService(UserRepository users, PasswordEncoder passwords, TokenService tokens) {
        this.users = users;
        this.passwords = passwords;
        this.tokens = tokens;
        this.dummyHash = passwords.encode(UUID.randomUUID().toString());
    }

    public UserResponse register(RegisterRequest request) {
        var user = new User(request.fullName(), request.email(), passwords.encode(request.password()));
        try {
            // The repository transaction finishes before we translate a concurrent duplicate.
            return UserResponse.from(users.saveAndFlush(user));
        } catch (DataIntegrityViolationException error) {
            if (error.getMostSpecificCause() instanceof SQLException sql && sql.getErrorCode() == 1062
                    && sql.getMessage().contains("uk_users_email")) {
                throw new AuthException(EMAIL_ALREADY_EXISTS);
            }
            throw error;
        }
    }

    public LoginResponse login(LoginRequest request) {
        var user = users.findByEmail(request.email());
        boolean matches = passwords.matches(request.password(), user.map(User::passwordHash).orElse(dummyHash));
        if (!matches || user.isEmpty()) {
            throw new AuthException(INVALID_CREDENTIALS);
        }
        var profile = UserResponse.from(user.get());
        return new LoginResponse(tokens.issue(profile.id()), "Bearer", TokenService.LIFETIME.toSeconds(), profile);
    }

    public UserResponse current(long id) {
        return users.findById(id).map(UserResponse::from).orElseThrow(() -> new AuthException(UNAUTHORIZED));
    }
}
