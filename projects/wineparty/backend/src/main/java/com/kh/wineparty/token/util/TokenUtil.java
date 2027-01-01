package com.kh.wineparty.token.util;
import com.kh.wineparty.auth.model.vo.CustomUserDetails;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import javax.crypto.SecretKey;
import java.time.*;
import java.util.*;
@Component
public class TokenUtil {
    @Value("${jwt.secret}") private String secret;
    @Value("${jwt.access-minutes}") private long minutes;
    private SecretKey key;
    @PostConstruct
    public void init() { key = Keys.hmacShaKeyFor(Base64.getDecoder().decode(secret)); }
    public String getAccessToken(CustomUserDetails user) {
        return createToken(user, Duration.ofMinutes(minutes), "access");
    }
    public String getRefreshToken(CustomUserDetails user) {
        return createToken(user, Duration.ofDays(1), "refresh");
    }
    private String createToken(CustomUserDetails user, Duration duration, String type) {
        Instant now = Instant.now();
        return Jwts.builder().subject(user.getUsername()).issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(duration)))
                .claim("type",type).signWith(key).compact();
    }
    public Claims parseJwt(String token) {
        Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
        if (!"access".equals(claims.get("type",String.class)) || claims.getSubject() == null)
            throw new JwtException("유효하지 않은 액세스 토큰입니다.");
        return claims;
    }
}
