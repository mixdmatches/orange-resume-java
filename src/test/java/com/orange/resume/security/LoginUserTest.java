package com.orange.resume.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LoginUserTest {

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void currentReturnsLoginUserFromSecurityContext() {
        LoginUser expected = new LoginUser(42, "user", "token-id");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(expected, null, Collections.emptyList()));

        assertEquals(expected, LoginUser.current());
    }

    @Test
    void currentFailsWhenNoLoginUserIsAuthenticated() {
        assertThrows(IllegalStateException.class, LoginUser::current);
    }
}
