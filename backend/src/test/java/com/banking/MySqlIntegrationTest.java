package com.banking;

import java.security.SecureRandom;
import java.util.HexFormat;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.mysql.MySQLContainer;

@SpringBootTest
@AutoConfigureMockMvc(printOnlyOnFailure = false, print = org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint.NONE)
@ActiveProfiles("test")
@Import(MySqlIntegrationTest.Database.class)
abstract class MySqlIntegrationTest {
    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        String secret = HexFormat.of().formatHex(new SecureRandom().generateSeed(32));
        registry.add("app.jwt.secret", () -> secret);
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class Database {
        @Bean
        @ServiceConnection
        MySQLContainer mysql() {
            // Avoid Docker Desktop clock skew for the ephemeral database certificate.
            return new MySQLContainer("mysql:8.4")
                    .withUrlParam("sslMode", "DISABLED")
                    .withUrlParam("allowPublicKeyRetrieval", "true")
                    .withCommand("--innodb-buffer-pool-size=32M", "--performance-schema=OFF");
        }
    }
}
