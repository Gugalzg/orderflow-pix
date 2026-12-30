package com.orderflow.orders.security;

import com.orderflow.orders.domain.entity.User;
import com.orderflow.orders.domain.enums.UserRole;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String VALID_SECRET = "test-jwt-secret-key-with-more-than-32-bytes-1234";

    @Test
    void shouldGenerateAndValidateToken() {
        JwtService jwtService = new JwtService(VALID_SECRET, 3600);
        User user = new User("Maria", "maria@orderflow.com", "41999990000", "hash", UserRole.ADMIN);
        user.setId(7L);

        String token = jwtService.generateToken(user);

        assertThat(jwtService.isValid(token)).isTrue();
        assertThat(jwtService.extractSubject(token)).isEqualTo("maria@orderflow.com");
    }

    @Test
    void shouldRejectTamperedOrMalformedToken() {
        JwtService jwtService = new JwtService(VALID_SECRET, 3600);

        assertThat(jwtService.isValid("not-a-valid-jwt")).isFalse();
        assertThat(jwtService.isValid("eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJ0ZXN0In0.invalidsig")).isFalse();
    }

    @Test
    void shouldFailFastWhenSecretIsTooShort() {
        assertThatThrownBy(() -> new JwtService("short-secret", 3600))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("32 bytes");
    }
}
