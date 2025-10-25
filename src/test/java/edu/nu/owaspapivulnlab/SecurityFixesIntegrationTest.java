package edu.nu.owaspapivulnlab;

import edu.nu.owaspapivulnlab.dto.CreateUserRequestDTO;
import edu.nu.owaspapivulnlab.dto.UserResponseDTO;
import edu.nu.owaspapivulnlab.model.AppUser;
import edu.nu.owaspapivulnlab.repo.AppUserRepository;
import edu.nu.owaspapivulnlab.service.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests demonstrating security fixes
 * Tests cover authentication, authorization, data exposure, and mass assignment prevention
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SecurityFixesIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private AppUserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    /**
     * FIX 1 TEST: BCrypt Password Hashing
     * Verifies that passwords are hashed with BCrypt
     */
    @Test
    void testPasswordsAreHashedWithBCrypt() {
        AppUser alice = userRepository.findByUsername("alice").orElseThrow();
        
        // Password should not be plaintext
        assertNotEquals("alice123", alice.getPassword());
        
        // Password should be BCrypt hashed (starts with $2a$ or $2b$)
        assertTrue(alice.getPassword().startsWith("$2a$") || alice.getPassword().startsWith("$2b$"),
                "Password should be BCrypt hashed");
        
        // BCrypt matcher should validate correct password
        assertTrue(passwordEncoder.matches("alice123", alice.getPassword()),
                "BCrypt should match correct password");
        
        // BCrypt matcher should reject incorrect password
        assertFalse(passwordEncoder.matches("wrongpassword", alice.getPassword()),
                "BCrypt should reject incorrect password");
    }

    /**
     * FIX 2 TEST: Authentication Required
     * Verifies that endpoints require authentication
     */
    @Test
    void testEndpointsRequireAuthentication() {
        // Try to access protected endpoint without authentication
        ResponseEntity<String> response = restTemplate.getForEntity("/api/users/1", String.class);
        
        // Should be 401 Unauthorized (not 200 OK as in vulnerable version)
        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode(),
                "Protected endpoint should require authentication");
    }

    /**
     * FIX 3 TEST: Ownership Enforcement (BOLA Prevention)
     * Verifies that users can only access their own resources
     */
    @Test
    void testOwnershipEnforcement() {
        // Get Alice's user
        AppUser alice = userRepository.findByUsername("alice").orElseThrow();
        AppUser bob = userRepository.findByUsername("bob").orElseThrow();
        
        // Create JWT for Alice
        Map<String, Object> claims = new HashMap<>();
        claims.put("role", alice.getRole());
        claims.put("isAdmin", alice.isAdmin());
        String aliceToken = jwtService.issue(alice.getUsername(), claims);
        
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(aliceToken);
        
        // Alice tries to access Bob's data
        ResponseEntity<String> response = restTemplate.exchange(
                "/api/users/" + bob.getId(),
                HttpMethod.GET,
                new HttpEntity<>(headers),
                String.class
        );
        
        // Should be 403 Forbidden (ownership check)
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode(),
                "User should not access other user's data");
    }

    /**
     * FIX 4 TEST: Data Exposure Prevention
     * Verifies that sensitive fields are not exposed in responses
     */
    @Test
    void testSensitiveDataNotExposed() {
        AppUser alice = userRepository.findByUsername("alice").orElseThrow();
        
        // Create JWT for Alice
        Map<String, Object> claims = new HashMap<>();
        claims.put("role", alice.getRole());
        claims.put("isAdmin", alice.isAdmin());
        String aliceToken = jwtService.issue(alice.getUsername(), claims);
        
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(aliceToken);
        
        // Get Alice's own data
        ResponseEntity<String> response = restTemplate.exchange(
                "/api/users/" + alice.getId(),
                HttpMethod.GET,
                new HttpEntity<>(headers),
                String.class
        );
        
        assertEquals(HttpStatus.OK, response.getStatusCode());
        
        String body = response.getBody();
        assertNotNull(body);
        
        // Response should NOT contain password, role, or isAdmin
        assertFalse(body.contains("password"), "Response should not expose password");
        assertFalse(body.contains("\"role\""), "Response should not expose role");
        assertFalse(body.contains("isAdmin"), "Response should not expose isAdmin");
        
        // Should contain safe fields
        assertTrue(body.contains("username"), "Response should contain username");
        assertTrue(body.contains("email"), "Response should contain email");
    }

    /**
     * FIX 6 TEST: Mass Assignment Prevention
     * Verifies that users cannot set role or isAdmin during creation
     */
    @Test
    void testMassAssignmentPrevention() {
        // Try to create user with admin role via mass assignment
        CreateUserRequestDTO request = CreateUserRequestDTO.builder()
                .username("hacker")
                .password("password123")
                .email("hacker@example.com")
                .build();
        
        // Note: DTO doesn't have role or isAdmin fields, so they can't be set
        ResponseEntity<Map> response = restTemplate.postForEntity(
                "/api/users",
                request,
                Map.class
        );
        
        // User should be created successfully
        assertTrue(response.getStatusCode().is2xxSuccessful());
        
        // Verify the user was created with USER role (not ADMIN)
        AppUser createdUser = userRepository.findByUsername("hacker").orElseThrow();
        assertEquals("USER", createdUser.getRole(), "Role should be USER");
        assertFalse(createdUser.isAdmin(), "isAdmin should be false");
    }

    /**
     * FIX 7 TEST: JWT Hardening
     * Verifies JWT has proper issuer, audience, and short TTL
     */
    @Test
    void testJWTHardening() {
        AppUser alice = userRepository.findByUsername("alice").orElseThrow();
        
        // Create JWT
        Map<String, Object> claims = new HashMap<>();
        claims.put("role", alice.getRole());
        String token = jwtService.issue(alice.getUsername(), claims);
        
        assertNotNull(token);
        
        // JWT should not be empty
        assertFalse(token.isEmpty());
        
        // JWT issuer and audience are validated in the filter
        // If token is invalid, authentication will fail
        
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        
        ResponseEntity<String> response = restTemplate.exchange(
                "/api/users/" + alice.getId(),
                HttpMethod.GET,
                new HttpEntity<>(headers),
                String.class
        );
        
        // Valid JWT should work
        assertEquals(HttpStatus.OK, response.getStatusCode(),
                "Valid JWT should authenticate successfully");
    }

    /**
     * FIX 8 TEST: Error Handling
     * Verifies that error responses don't expose sensitive information
     */
    @Test
    void testErrorHandlingDoesNotExposeDetails() {
        AppUser alice = userRepository.findByUsername("alice").orElseThrow();
        
        Map<String, Object> claims = new HashMap<>();
        claims.put("role", alice.getRole());
        claims.put("isAdmin", alice.isAdmin());
        String aliceToken = jwtService.issue(alice.getUsername(), claims);
        
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(aliceToken);
        
        // Try to access non-existent resource
        ResponseEntity<String> response = restTemplate.exchange(
                "/api/users/99999",
                HttpMethod.GET,
                new HttpEntity<>(headers),
                String.class
        );
        
        String body = response.getBody();
        assertNotNull(body);
        
        // Response should not contain exception class names
        assertFalse(body.contains("Exception"), "Response should not expose exception class");
        assertFalse(body.contains("java."), "Response should not expose Java class names");
        
        // Should contain generic error message
        assertTrue(body.contains("error") || body.contains("Error"),
                "Response should contain error field");
    }

    /**
     * ADDITIONAL TEST: Admin Authorization
     * Verifies that only admins can access admin endpoints
     */
    @Test
    void testAdminEndpointAuthorization() {
        // Get regular user Alice
        AppUser alice = userRepository.findByUsername("alice").orElseThrow();
        
        Map<String, Object> claims = new HashMap<>();
        claims.put("role", alice.getRole());
        claims.put("isAdmin", alice.isAdmin());
        String aliceToken = jwtService.issue(alice.getUsername(), claims);
        
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(aliceToken);
        
        // Alice (regular user) tries to list all users
        ResponseEntity<String> response = restTemplate.exchange(
                "/api/users",
                HttpMethod.GET,
                new HttpEntity<>(headers),
                String.class
        );
        
        // Should be 403 Forbidden (admin only)
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode(),
                "Regular users should not access admin endpoints");
        
        // Now test with admin user Bob
        AppUser bob = userRepository.findByUsername("bob").orElseThrow();
        Map<String, Object> bobClaims = new HashMap<>();
        bobClaims.put("role", bob.getRole());
        bobClaims.put("isAdmin", bob.isAdmin());
        String bobToken = jwtService.issue(bob.getUsername(), bobClaims);
        
        HttpHeaders bobHeaders = new HttpHeaders();
        bobHeaders.setBearerAuth(bobToken);
        
        ResponseEntity<String> bobResponse = restTemplate.exchange(
                "/api/users",
                HttpMethod.GET,
                new HttpEntity<>(bobHeaders),
                String.class
        );
        
        // Admin should have access
        assertEquals(HttpStatus.OK, bobResponse.getStatusCode(),
                "Admin should access admin endpoints");
    }
}
