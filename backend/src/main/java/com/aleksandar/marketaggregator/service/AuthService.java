package com.aleksandar.marketaggregator.service;

import com.aleksandar.marketaggregator.config.AppProperties;
import com.aleksandar.marketaggregator.dto.AuthDtos.AuthResponse;
import com.aleksandar.marketaggregator.dto.AuthDtos.LoginRequest;
import com.aleksandar.marketaggregator.dto.AuthDtos.RegisterRequest;
import com.aleksandar.marketaggregator.dto.AuthDtos.UserDto;
import com.aleksandar.marketaggregator.exception.ApiException;
import com.aleksandar.marketaggregator.model.RefreshToken;
import com.aleksandar.marketaggregator.model.Role;
import com.aleksandar.marketaggregator.model.User;
import com.aleksandar.marketaggregator.repository.RefreshTokenRepository;
import com.aleksandar.marketaggregator.repository.UserRepository;
import com.aleksandar.marketaggregator.security.JwtService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

@Slf4j
@Service
public class AuthService {

    private static final SecureRandom RANDOM = new SecureRandom();

    public record AuthResult(AuthResponse response, String refreshToken) {
    }

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final AppProperties properties;

    public AuthService(UserRepository userRepository, RefreshTokenRepository refreshTokenRepository,
                       PasswordEncoder passwordEncoder, AuthenticationManager authenticationManager,
                       JwtService jwtService, AppProperties properties) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.properties = properties;
    }

    @Transactional
    public AuthResult register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("Веќе постои корисник со оваа е-пошта");
        }
        User user = new User();
        user.setEmail(email);
        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName().trim());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(Role.USER);
        userRepository.save(user);
        log.info("Registered new user {}", email);
        return issueTokens(user);
    }

    @Transactional
    public AuthResult login(LoginRequest request) {
        String email = normalizeEmail(request.email());
        authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(email, request.password()));
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> ApiException.unauthorized("Погрешна е-пошта или лозинка"));
        return issueTokens(user);
    }

    @Transactional(noRollbackFor = ApiException.class)
    public AuthResult refresh(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw ApiException.unauthorized("Сесијата истече, најавете се повторно");
        }
        RefreshToken token = refreshTokenRepository.findByTokenHash(hash(rawRefreshToken))
                .orElseThrow(() -> ApiException.unauthorized("Сесијата истече, најавете се повторно"));
        if (token.isRevoked()) {
            log.warn("Refresh token re-use detected for user {}", token.getUser().getId());
            revokeAll(token.getUser().getId());
            throw ApiException.unauthorized("Сесијата истече, најавете се повторно");
        }
        if (!token.isUsable()) {
            throw ApiException.unauthorized("Сесијата истече, најавете се повторно");
        }
        token.setRevoked(true);
        return issueTokens(token.getUser());
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }
        refreshTokenRepository.findByTokenHash(hash(rawRefreshToken)).ifPresent(t -> t.setRevoked(true));
    }

    @Transactional(readOnly = true)
    public UserDto getUser(Long userId) {
        return userRepository.findById(userId)
                .map(UserDto::of)
                .orElseThrow(() -> ApiException.unauthorized("Корисникот не постои"));
    }

    @Transactional
    public int purgeExpiredTokens() {
        return refreshTokenRepository.deleteExpiredOrRevoked(Instant.now());
    }

    private void revokeAll(Long userId) {
        refreshTokenRepository.revokeAllForUser(userId);
    }

    private AuthResult issueTokens(User user) {
        String raw = generateToken();
        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setUser(user);
        refreshToken.setTokenHash(hash(raw));
        refreshToken.setExpiresAt(Instant.now().plus(properties.jwt().refreshTokenTtl()));
        refreshTokenRepository.save(refreshToken);

        AuthResponse response = new AuthResponse(jwtService.createAccessToken(user),
                jwtService.getAccessTokenTtlSeconds(), UserDto.of(user));
        return new AuthResult(response, raw);
    }

    private static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private static String generateToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String hash(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
