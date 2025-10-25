package edu.nu.owaspapivulnlab.web;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import edu.nu.owaspapivulnlab.dto.CreateUserRequestDTO;
import edu.nu.owaspapivulnlab.dto.UserResponseDTO;
import edu.nu.owaspapivulnlab.model.AppUser;
import edu.nu.owaspapivulnlab.repo.AppUserRepository;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/users")
public class UserController {
    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;

    public UserController(AppUserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    // FIX(API1: BOLA/IDOR) - Added ownership check: users can only get their own data
    // FIX(API3: Excessive Data Exposure) - Return DTO instead of entity
    @GetMapping("/{id}")
    public ResponseEntity<?> get(@PathVariable Long id, Authentication auth) {
        if (auth == null) {
            return ResponseEntity.status(401).body(Map.of("error", "Unauthorized"));
        }
        
        AppUser requestedUser = users.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found"));
        
        // Get current user
        AppUser currentUser = users.findByUsername(auth.getName())
                .orElseThrow(() -> new RuntimeException("Current user not found"));
        
        // FIX: Only allow users to access their own data (or admins can access any)
        boolean isAdmin = currentUser.isAdmin();
        if (!currentUser.getId().equals(id) && !isAdmin) {
            return ResponseEntity.status(403).body(Map.of("error", "Access denied: You can only access your own data"));
        }
        
        // FIX(API3): Return DTO without sensitive fields
        UserResponseDTO response = UserResponseDTO.builder()
                .id(requestedUser.getId())
                .username(requestedUser.getUsername())
                .email(requestedUser.getEmail())
                .build();
        
        return ResponseEntity.ok(response);
    }

    // FIX(API6: Mass Assignment) - Use DTO to prevent setting role/isAdmin
    @PostMapping
    public ResponseEntity<?> create(@Valid @RequestBody CreateUserRequestDTO request) {
        // Check if username already exists
        if (users.findByUsername(request.getUsername()).isPresent()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Username already exists"));
        }
        
        // FIX: Server-side sets role and isAdmin, client cannot override
        AppUser newUser = AppUser.builder()
                .username(request.getUsername())
                .password(passwordEncoder.encode(request.getPassword()))
                .email(request.getEmail())
                .role("USER")  // Always set to USER
                .isAdmin(false)  // Always set to false
                .build();
        
        AppUser saved = users.save(newUser);
        
        // Return DTO without sensitive fields
        UserResponseDTO response = UserResponseDTO.builder()
                .id(saved.getId())
                .username(saved.getUsername())
                .email(saved.getEmail())
                .build();
        
        return ResponseEntity.ok(response);
    }

    // FIX(API9: Improper Inventory): Endpoint remains but with better access control
    // FIX(API3): Return DTOs without sensitive fields
    @GetMapping("/search")
    public ResponseEntity<?> search(@RequestParam String q, Authentication auth) {
        // Only authenticated users can search
        if (auth == null) {
            return ResponseEntity.status(401).body(Map.of("error", "Unauthorized"));
        }
        
        List<UserResponseDTO> results = users.search(q).stream()
                .map(user -> UserResponseDTO.builder()
                        .id(user.getId())
                        .username(user.getUsername())
                        .email(user.getEmail())
                        .build())
                .collect(Collectors.toList());
        
        return ResponseEntity.ok(results);
    }

    // FIX(API3: Excessive Data Exposure) - Restrict access to admins only and return DTOs
    @GetMapping
    public ResponseEntity<?> list(Authentication auth) {
        if (auth == null) {
            return ResponseEntity.status(401).body(Map.of("error", "Unauthorized"));
        }
        
        AppUser currentUser = users.findByUsername(auth.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));
        
        // FIX: Only admins can list all users
        if (!currentUser.isAdmin()) {
            return ResponseEntity.status(403).body(Map.of("error", "Access denied: Admin only"));
        }
        
        // FIX(API3): Return DTOs without sensitive fields
        List<UserResponseDTO> results = users.findAll().stream()
                .map(user -> UserResponseDTO.builder()
                        .id(user.getId())
                        .username(user.getUsername())
                        .email(user.getEmail())
                        .build())
                .collect(Collectors.toList());
        
        return ResponseEntity.ok(results);
    }

    // FIX(API5: Broken Function Level Authorization) - Only admins or self can delete
    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable Long id, Authentication auth) {
        if (auth == null) {
            return ResponseEntity.status(401).body(Map.of("error", "Unauthorized"));
        }
        
        AppUser currentUser = users.findByUsername(auth.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));
        
        // FIX: Only allow admins to delete users, or users to delete themselves
        boolean isAdmin = currentUser.isAdmin();
        boolean isOwnAccount = currentUser.getId().equals(id);
        
        if (!isAdmin && !isOwnAccount) {
            return ResponseEntity.status(403).body(Map.of("error", "Access denied: You can only delete your own account"));
        }
        
        users.deleteById(id);
        Map<String, String> response = new HashMap<>();
        response.put("status", "deleted");
        return ResponseEntity.ok(response);
    }
}
