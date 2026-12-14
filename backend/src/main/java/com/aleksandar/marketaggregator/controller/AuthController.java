package com.aleksandar.marketaggregator.controller;

import com.aleksandar.marketaggregator.config.AppProperties;
import com.aleksandar.marketaggregator.dto.AuthDtos.AuthResponse;
import com.aleksandar.marketaggregator.dto.AuthDtos.LoginRequest;
import com.aleksandar.marketaggregator.dto.AuthDtos.RegisterRequest;
import com.aleksandar.marketaggregator.dto.AuthDtos.UserDto;
import com.aleksandar.marketaggregator.security.AuthUser;
import com.aleksandar.marketaggregator.service.AuthService;
import com.aleksandar.marketaggregator.service.AuthService.AuthResult;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final String COOKIE_PATH = "/api/auth";

    private final AuthService authService;
    private final AppProperties.Jwt jwtConfig;

    public AuthController(AuthService authService, AppProperties properties) {
        this.authService = authService;
        this.jwtConfig = properties.jwt();
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return withCookie(authService.register(request), HttpStatus.CREATED);
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return withCookie(authService.login(request), HttpStatus.OK);
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(@CookieValue(name = "${app.jwt.refresh-cookie-name}", required = false)
                                                String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            return ResponseEntity.noContent().build();
        }
        return withCookie(authService.refresh(refreshToken), HttpStatus.OK);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@CookieValue(name = "${app.jwt.refresh-cookie-name}", required = false)
                                       String refreshToken) {
        authService.logout(refreshToken);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO).toString())
                .build();
    }

    @GetMapping("/me")
    public UserDto me(@AuthenticationPrincipal AuthUser user) {
        return authService.getUser(user.id());
    }

    private ResponseEntity<AuthResponse> withCookie(AuthResult result, HttpStatus status) {
        return ResponseEntity.status(status)
                .header(HttpHeaders.SET_COOKIE, cookie(result.refreshToken(), jwtConfig.refreshTokenTtl()).toString())
                .body(result.response());
    }

    private ResponseCookie cookie(String value, Duration maxAge) {
        return ResponseCookie.from(jwtConfig.refreshCookieName(), value)
                .httpOnly(true)
                .secure(jwtConfig.cookieSecure())
                .sameSite("Strict")
                .path(COOKIE_PATH)
                .maxAge(maxAge)
                .build();
    }
}
