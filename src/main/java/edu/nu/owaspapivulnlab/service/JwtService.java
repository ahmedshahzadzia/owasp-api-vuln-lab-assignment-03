package edu.nu.owaspapivulnlab.service;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;

@Service
public class JwtService {

    @Value("${app.jwt.secret}")
    private String secret;

    @Value("${app.jwt.ttl-seconds}")
    private long ttlSeconds;

    @Value("${app.jwt.issuer}")
    private String issuer;

    @Value("${app.jwt.audience}")
    private String audience;

    // FIX(API8 - Security Misconfiguration): Harden JWT with proper signing, short TTL, issuer/audience
    public String issue(String subject, Map<String, Object> claims) {
        long now = System.currentTimeMillis();
        SecretKey key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        
        return Jwts.builder()
                .setSubject(subject)
                .addClaims(claims)
                .setIssuedAt(new Date(now))
                .setExpiration(new Date(now + ttlSeconds * 1000))
                // FIX: Add issuer and audience for better JWT validation
                .setIssuer(issuer)
                .setAudience(audience)
                // FIX: Use modern signWith method with proper SecretKey
                .signWith(key)
                .compact();
    }
    
    /**
     * FIX(API8): Added getter for issuer to be used in JWT filter validation
     */
    public String getIssuer() {
        return issuer;
    }
    
    /**
     * FIX(API8): Added getter for audience to be used in JWT filter validation
     */
    public String getAudience() {
        return audience;
    }
}
