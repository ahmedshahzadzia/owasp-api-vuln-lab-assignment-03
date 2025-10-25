package edu.nu.owaspapivulnlab.web;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

import java.util.HashMap;
import java.util.Map;

/**
 * FIX(API7 - Security Misconfiguration): Reduced error verbosity to prevent information leakage
 * Errors are logged for debugging but only generic messages are returned to clients
 */
@ControllerAdvice
public class GlobalErrorHandler {
    
    private static final Logger logger = LoggerFactory.getLogger(GlobalErrorHandler.class);
    
    @Value("${spring.profiles.active:dev}")
    private String activeProfile;

    @ExceptionHandler(Exception.class)
    public ResponseEntity<?> all(Exception e) {
        // FIX: Log the full error for debugging (server-side only)
        logger.error("Unexpected error occurred", e);
        
        Map<String, String> errorMap = new HashMap<>();
        // FIX: Return generic error message to client (don't expose internals)
        errorMap.put("error", "An unexpected error occurred");
        errorMap.put("message", "Please contact support if the problem persists");
        
        // Only in development mode, include more details
        if ("dev".equals(activeProfile)) {
            errorMap.put("devMessage", e.getMessage());
        }
        
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(errorMap);
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<?> db(DataAccessException e) {
        // FIX: Log the database error for debugging (server-side only)
        logger.error("Database error occurred", e);
        
        Map<String, String> errorMap = new HashMap<>();
        // FIX: Return generic database error message (don't expose database details)
        errorMap.put("error", "A data access error occurred");
        errorMap.put("message", "Please try again later");
        
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(errorMap);
    }
    
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<?> illegalArgument(IllegalArgumentException e) {
        // FIX: Log validation errors
        logger.warn("Validation error: {}", e.getMessage());
        
        Map<String, String> errorMap = new HashMap<>();
        errorMap.put("error", "Invalid request");
        // It's safe to return validation error messages as they're user input related
        errorMap.put("message", e.getMessage());
        
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(errorMap);
    }
    
    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<?> runtime(RuntimeException e) {
        // FIX: Log runtime errors
        logger.error("Runtime error occurred", e);
        
        Map<String, String> errorMap = new HashMap<>();
        // Check if it's a "not found" type error
        if (e.getMessage() != null && e.getMessage().toLowerCase().contains("not found")) {
            errorMap.put("error", "Resource not found");
            errorMap.put("message", e.getMessage());
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(errorMap);
        }
        
        // Generic runtime error
        errorMap.put("error", "An error occurred while processing your request");
        errorMap.put("message", "Please try again");
        
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(errorMap);
    }
}
