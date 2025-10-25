package edu.nu.owaspapivulnlab.service;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.Refill;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * FIX(API4 - Unrestricted Resource Consumption): Rate limiting service using Bucket4j
 * Prevents abuse of sensitive endpoints like login and transfer operations
 */
@Service
public class RateLimitService {
    private final Map<String, Bucket> cache = new ConcurrentHashMap<>();

    /**
     * Resolve a bucket for the given key with specified capacity and refill rate
     * @param key Unique identifier (e.g., username or IP address)
     * @param capacity Maximum tokens in bucket
     * @param refillTokens Number of tokens to refill
     * @param refillDuration Duration for refill
     * @return Bucket for rate limiting
     */
    public Bucket resolveBucket(String key, long capacity, long refillTokens, Duration refillDuration) {
        return cache.computeIfAbsent(key, k -> createNewBucket(capacity, refillTokens, refillDuration));
    }

    private Bucket createNewBucket(long capacity, long refillTokens, Duration refillDuration) {
        Bandwidth limit = Bandwidth.classic(capacity, Refill.intervally(refillTokens, refillDuration));
        return Bucket.builder()
                .addLimit(limit)
                .build();
    }

    /**
     * Check if a request should be rate limited for login attempts
     * Allows 5 login attempts per minute per user
     */
    public boolean isLoginAllowed(String username) {
        Bucket bucket = resolveBucket("login:" + username, 5, 5, Duration.ofMinutes(1));
        return bucket.tryConsume(1);
    }

    /**
     * Check if a request should be rate limited for transfer operations
     * Allows 10 transfers per minute per user
     */
    public boolean isTransferAllowed(String username) {
        Bucket bucket = resolveBucket("transfer:" + username, 10, 10, Duration.ofMinutes(1));
        return bucket.tryConsume(1);
    }

    /**
     * Check if a request should be rate limited for signup attempts
     * Allows 3 signups per hour per IP
     */
    public boolean isSignupAllowed(String identifier) {
        Bucket bucket = resolveBucket("signup:" + identifier, 3, 3, Duration.ofHours(1));
        return bucket.tryConsume(1);
    }
}
