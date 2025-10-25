package edu.nu.owaspapivulnlab.web;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import edu.nu.owaspapivulnlab.model.AppUser;
import edu.nu.owaspapivulnlab.repo.AppUserRepository;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/users")
public class UserController {
    private final AppUserRepository users;

    public UserController(AppUserRepository users) {
        this.users = users;
    }

    // FIX(API1: BOLA/IDOR) - Added ownership check: users can only get their own data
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
        
        return ResponseEntity.ok(requestedUser);
    }

    // FIX(API6: Mass Assignment) - This endpoint will be further restricted with DTOs
    @PostMapping
    public AppUser create(@Valid @RequestBody AppUser body) {
        // Note: This still has mass assignment issues - will be fixed with DTOs in next commit
        return users.save(body);
    }

    // FIX(API9: Improper Inventory): Endpoint remains but with better access control
    @GetMapping("/search")
    public List<AppUser> search(@RequestParam String q, Authentication auth) {
        // Only authenticated users can search
        if (auth == null) {
            throw new RuntimeException("Unauthorized");
        }
        return users.search(q);
    }

    // FIX(API3: Excessive Data Exposure) - Restrict access to admins only
    // Note: Still exposes sensitive data - will be fixed with DTOs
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
        
        return ResponseEntity.ok(users.findAll());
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
