package edu.nu.owaspapivulnlab.web;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import edu.nu.owaspapivulnlab.dto.AccountResponseDTO;
import edu.nu.owaspapivulnlab.dto.TransferRequestDTO;
import edu.nu.owaspapivulnlab.model.Account;
import edu.nu.owaspapivulnlab.model.AppUser;
import edu.nu.owaspapivulnlab.repo.AccountRepository;
import edu.nu.owaspapivulnlab.repo.AppUserRepository;
import edu.nu.owaspapivulnlab.service.RateLimitService;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/accounts")
public class AccountController {

    private final AccountRepository accounts;
    private final AppUserRepository users;
    private final RateLimitService rateLimitService;

    public AccountController(AccountRepository accounts, AppUserRepository users, RateLimitService rateLimitService) {
        this.accounts = accounts;
        this.users = users;
        this.rateLimitService = rateLimitService;
    }

    // FIX(API1: BOLA/IDOR) - Added ownership check: verify account belongs to authenticated user
    // FIX(API3: Excessive Data Exposure) - Return only balance, not full account details
    @GetMapping("/{id}/balance")
    public ResponseEntity<?> balance(@PathVariable Long id, Authentication auth) {
        if (auth == null) {
            return ResponseEntity.status(401).body(Map.of("error", "Unauthorized"));
        }
        
        Account account = accounts.findById(id)
                .orElseThrow(() -> new RuntimeException("Account not found"));
        
        // Get current user
        AppUser currentUser = users.findByUsername(auth.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));
        
        // FIX: Verify ownership - user can only access their own account
        if (!account.getOwnerUserId().equals(currentUser.getId())) {
            return ResponseEntity.status(403).body(Map.of("error", "Access denied: You don't own this account"));
        }
        
        return ResponseEntity.ok(Map.of("balance", account.getBalance()));
    }

    // FIX(API1/API5: BOLA + Broken Function Level Authorization) - Added ownership check on transfer
    // FIX(API9: Improper Assets Management) - Use DTO with validation
    // FIX(API4: Unrestricted Resource Consumption) - Added rate limiting
    @PostMapping("/{id}/transfer")
    public ResponseEntity<?> transfer(@PathVariable Long id, @Valid @RequestBody TransferRequestDTO request, Authentication auth) {
        if (auth == null) {
            return ResponseEntity.status(401).body(Map.of("error", "Unauthorized"));
        }
        
        // FIX: Apply rate limiting to prevent abuse of transfer operations
        if (!rateLimitService.isTransferAllowed(auth.getName())) {
            return ResponseEntity.status(429).body(Map.of("error", "Too many transfer attempts. Please try again later."));
        }
        
        Account account = accounts.findById(id)
                .orElseThrow(() -> new RuntimeException("Account not found"));
        
        // Get current user
        AppUser currentUser = users.findByUsername(auth.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));
        
        // FIX: Verify ownership - user can only transfer from their own account
        if (!account.getOwnerUserId().equals(currentUser.getId())) {
            return ResponseEntity.status(403).body(Map.of("error", "Access denied: You don't own this account"));
        }
        
        // FIX(API9): Validate sufficient balance
        if (account.getBalance() < request.getAmount()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Insufficient balance"));
        }
        
        account.setBalance(account.getBalance() - request.getAmount());
        accounts.save(account);
        Map<String, Object> response = new HashMap<>();
        response.put("status", "ok");
        response.put("remaining", account.getBalance());
        return ResponseEntity.ok(response);
    }

    // FIX(API3: Excessive Data Exposure) - Return DTOs without ownerUserId
    @GetMapping("/mine")
    public ResponseEntity<?> mine(Authentication auth) {
        if (auth == null) {
            return ResponseEntity.status(401).body(Map.of("error", "Unauthorized"));
        }
        
        AppUser me = users.findByUsername(auth.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));
        
        List<AccountResponseDTO> accountDTOs = accounts.findByOwnerUserId(me.getId()).stream()
                .map(account -> AccountResponseDTO.builder()
                        .id(account.getId())
                        .iban(account.getIban())
                        .balance(account.getBalance())
                        .build())
                .collect(Collectors.toList());
        
        return ResponseEntity.ok(accountDTOs);
    }
}
