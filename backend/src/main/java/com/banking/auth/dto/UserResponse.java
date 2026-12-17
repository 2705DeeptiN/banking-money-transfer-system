package com.banking.auth.dto;

import com.banking.user.entity.User;

public record UserResponse(long id, String fullName, String email) {
    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getFullName(), user.getEmail());
    }
}
