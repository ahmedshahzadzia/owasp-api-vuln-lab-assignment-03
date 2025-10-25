package edu.nu.owaspapivulnlab.dto;

import jakarta.validation.constraints.Email;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * FIX(API6 - Mass Assignment): Request DTO for updating users without sensitive fields
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateUserRequestDTO {
    private String email;
    private String password;
    
    // Note: username, role, and isAdmin are intentionally excluded
}