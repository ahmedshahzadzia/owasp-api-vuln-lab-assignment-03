package edu.nu.owaspapivulnlab.web;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import edu.nu.owaspapivulnlab.model.AppUser;
import edu.nu.owaspapivulnlab.repo.AppUserRepository;
import edu.nu.owaspapivulnlab.service.JwtService;
import edu.nu.owaspapivulnlab.service.RateLimitService;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AppUserRepository users;
    private final JwtService jwt;
    private final PasswordEncoder passwordEncoder;
    private final RateLimitService rateLimitService;

    public AuthController(AppUserRepository users, JwtService jwt, PasswordEncoder passwordEncoder, RateLimitService rateLimitService) {
        this.users = users;
        this.jwt = jwt;
        this.passwordEncoder = passwordEncoder;
        this.rateLimitService = rateLimitService;
    }

    public static class LoginReq {
        @NotBlank
        private String username;
        @NotBlank
        private String password;

        public LoginReq() {}

        public LoginReq(String username, String password) {
            this.username = username;
            this.password = password;
        }

        public String username() { return username; }
        public String password() { return password; }

        public void setUsername(String username) { this.username = username; }
        public void setPassword(String password) { this.password = password; }
    }

    // FIX(API2 - Broken Authentication): Add signup endpoint for user registration
    public static class SignupReq {
        @NotBlank
        private String username;
        @NotBlank
        private String password;
        @Email
        @NotBlank
        private String email;

        public SignupReq() {}

        public String getUsername() { return username; }
        public String getPassword() { return password; }
        public String getEmail() { return email; }

        public void setUsername(String username) { this.username = username; }
        public void setPassword(String password) { this.password = password; }
        public void setEmail(String email) { this.email = email; }
    }

    public static class TokenRes {
        private String token;

        public TokenRes() {}

        public TokenRes(String token) {
            this.token = token;
        }

        public String getToken() { return token; }
        public void setToken(String token) { this.token = token; }
    }

    // FIX(API2 - Broken Authentication): Added signup endpoint with BCrypt password hashing
    // FIX(API4 - Unrestricted Resource Consumption): Added rate limiting for signup
    @PostMapping("/signup")
    public ResponseEntity<?> signup(@RequestBody SignupReq req) {
        // FIX: Apply rate limiting to prevent signup abuse
        if (!rateLimitService.isSignupAllowed(req.getUsername())) {
            return ResponseEntity.status(429).body(Map.of("error", "Too many signup attempts. Please try again later."));
        }
        
        // Check if username already exists
        if (users.findByUsername(req.getUsername()).isPresent()) {
            Map<String, String> error = new HashMap<>();
            error.put("error", "Username already exists");
            return ResponseEntity.badRequest().body(error);
        }

        // Create new user with hashed password and default role
        AppUser newUser = AppUser.builder()
                .username(req.getUsername())
                .password(passwordEncoder.encode(req.getPassword()))
                .email(req.getEmail())
                .role("USER")
                .isAdmin(false)
                .build();
        
        users.save(newUser);
        
        // Issue JWT token for the new user
        Map<String, Object> claims = new HashMap<>();
        claims.put("role", newUser.getRole());
        claims.put("isAdmin", newUser.isAdmin());
        String token = jwt.issue(newUser.getUsername(), claims);
        
        return ResponseEntity.ok(new TokenRes(token));
    }

    // FIX(API4 - Unrestricted Resource Consumption): Added rate limiting for login
    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginReq req) {
        // FIX: Apply rate limiting to prevent brute force attacks
        if (!rateLimitService.isLoginAllowed(req.username())) {
            return ResponseEntity.status(429).body(Map.of("error", "Too many login attempts. Please try again later."));
        }
        
        // FIX(API2 - Broken Authentication): Use BCrypt to verify password instead of plaintext comparison
        AppUser user = users.findByUsername(req.username()).orElse(null);
        if (user != null && passwordEncoder.matches(req.password(), user.getPassword())) {
            Map<String, Object> claims = new HashMap<>();
            claims.put("role", user.getRole());
            claims.put("isAdmin", user.isAdmin());
            String token = jwt.issue(user.getUsername(), claims);
            return ResponseEntity.ok(new TokenRes(token));
        }
        Map<String, String> error = new HashMap<>();
        error.put("error", "invalid credentials");
        return ResponseEntity.status(401).body(error);
    }
}
