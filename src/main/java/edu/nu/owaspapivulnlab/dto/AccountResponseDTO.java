package edu.nu.owaspapivulnlab.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * FIX(API3 - Excessive Data Exposure): DTO for account responses
 * Provides controlled exposure of account data
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AccountResponseDTO {
    private Long id;
    private String iban;
    private Double balance;
    
    // Note: ownerUserId is intentionally excluded for security
}