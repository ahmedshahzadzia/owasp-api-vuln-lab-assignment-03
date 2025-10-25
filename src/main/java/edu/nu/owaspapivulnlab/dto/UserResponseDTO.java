package edu.nu.owaspapivulnlab.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * FIX(API3 - Excessive Data Exposure): DTO for user responses that excludes sensitive fields
 * This prevents exposure of password, role, and admin status to clients
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserResponseDTO {
    private Long id;
    private String username;
    private String email;
    
    // Note: password, role, and isAdmin are intentionally excluded
}