package com.huangxin.tds.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * JWT 工具(HS256, 规格书 6.5: 载荷含 userId/roleCode/channelId/exp).
 */
@Component
public class JwtUtil {

    private final SecretKey key;
    private final long expireMillis;

    public JwtUtil(@Value("${tds.jwt.secret}") String secret,
                   @Value("${tds.jwt.expire-hours:24}") int expireHours) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expireMillis = (long) expireHours * 3600_000L;
    }

    public String generate(LoginUser user) {
        Date now = new Date();
        return Jwts.builder()
                .subject(user.getUsername())
                .claim("userId", user.getUserId())
                .claim("roleCode", user.getRoleCode())
                .claim("channelId", user.getChannelId())
                .issuedAt(now)
                .expiration(new Date(now.getTime() + expireMillis))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    public LoginUser parse(String token) {
        Claims c = Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
        Long channelId = c.get("channelId", Long.class);
        return LoginUser.builder()
                .userId(c.get("userId", Long.class))
                .username(c.getSubject())
                .roleCode(c.get("roleCode", String.class))
                .channelId(channelId)
                .build();
    }

    public boolean isExpired(String token) {
        try {
            Date exp = Jwts.parser().verifyWith(key).build()
                    .parseSignedClaims(token).getPayload().getExpiration();
            return exp == null || exp.before(new Date());
        } catch (Exception e) {
            return true;
        }
    }
}
