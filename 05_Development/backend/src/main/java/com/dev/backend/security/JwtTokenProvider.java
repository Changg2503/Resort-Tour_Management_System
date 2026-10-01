package com.dev.backend.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.UnsupportedJwtException;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SignatureException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 * Sinh va xac thuc JWT access token (HS256, jjwt 0.12.x).
 * BR-BIZ-03: access token song 15 phut (app.jwt.expiration-ms), mang claim typ=access.
 * Refresh token KHONG con la JWT: la chuoi ngau nhien luu SHA-256 trong DB (RefreshTokenServiceImpl),
 * nen moi JWT khong co typ=access (vd refresh JWT cu typ=refresh) deu bi tu choi khi dung lam access.
 */
@Component
@Slf4j
public class JwtTokenProvider {

    public static final String CLAIM_TYPE = "typ";
    public static final String TYPE_ACCESS = "access";

    private final SecretKey secretKey;
    private final long accessTokenMs;
    private final long refreshTokenMs;

    public JwtTokenProvider(
            @Value("${app.jwt.secret}") String jwtSecret,
            @Value("${app.jwt.expiration-ms}") long accessTokenMs,
            @Value("${app.jwt.refresh-expiration-ms}") long refreshTokenMs) {
        byte[] keyBytes = jwtSecret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < 32) {
            throw new IllegalStateException(
                    "app.jwt.secret phai dai toi thieu 32 byte cho thuat toan HS256.");
        }
        this.secretKey = Keys.hmacShaKeyFor(keyBytes);
        this.accessTokenMs = accessTokenMs;
        this.refreshTokenMs = refreshTokenMs;
    }

    /** Claim lay tu chinh nguoi dung dang dang nhap, khong hardcode. */
    public String generateAccessToken(CustomUserDetails user) {
        List<String> roles = user.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .toList();

        Date now = new Date();
        return Jwts.builder()
                .subject(user.getUsername())
                .claim("uid", user.getId())
                .claim("roles", roles)
                .claim(CLAIM_TYPE, TYPE_ACCESS)
                .id(UUID.randomUUID().toString())
                .issuedAt(now)
                .expiration(new Date(now.getTime() + accessTokenMs))
                .signWith(secretKey)
                .compact();
    }

    /** Thoi gian song cua access token (giay) — tra ve client trong LoginResponse.expiresIn. */
    public long getAccessTokenValiditySeconds() {
        return accessTokenMs / 1000;
    }

    /** Thoi gian song cua refresh token (ms) — BR-BIZ-03: 7 ngay. */
    public long getRefreshTokenValidityMs() {
        return refreshTokenMs;
    }

    public String getEmailFromJWT(String token) {
        return parseClaims(token).getSubject();
    }

    public String getUserIdFromJWT(String token) {
        return parseClaims(token).get("uid", String.class);
    }

    private Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public boolean validateToken(String token) {
        try {
            parseClaims(token);
            return true;
        } catch (SignatureException e) {
            log.warn("Chu ky JWT khong hop le");
        } catch (MalformedJwtException e) {
            log.warn("JWT khong dung dinh dang");
        } catch (ExpiredJwtException e) {
            log.debug("JWT da het han");
        } catch (UnsupportedJwtException e) {
            log.warn("JWT khong duoc ho tro");
        } catch (IllegalArgumentException | JwtException e) {
            log.warn("JWT rong hoac khong doc duoc");
        }
        return false;
    }

    /**
     * Hop le ve chu ky/han VA dung loai access token (BR-BIZ-03).
     * Dung o JwtAuthenticationFilter va logout — refresh JWT cu (typ=refresh) bi tu choi.
     */
    public boolean validateAccessToken(String token) {
        if (!validateToken(token)) return false;
        try {
            return TYPE_ACCESS.equals(parseClaims(token).get(CLAIM_TYPE, String.class));
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    public Date getExpirationFromJWT(String token) {
        return parseClaims(token).getExpiration();
    }
}
