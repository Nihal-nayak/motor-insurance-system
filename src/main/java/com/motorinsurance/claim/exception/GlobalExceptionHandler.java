
package com.motorinsurance.claim.exception;

import com.motorinsurance.policy.exception.PolicyNotFoundException;

import com.motorinsurance.user.exception.UserValidationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

/**
 * Global exception handler for the Motor Insurance application.
 *
 * Converts application exceptions into meaningful HTTP responses
 * so API clients receive clear error messages.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * Handles requests for claims that do not exist.
     *
     * HTTP Status: 404 Not Found
     */
    @ExceptionHandler(ClaimNotFoundException.class)
    public ResponseEntity<Map<String, String>> handleClaimNotFound(
            ClaimNotFoundException exception) {

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(Map.of(
                        "error", "Claim Not Found",
                        "message", exception.getMessage()
                ));
    }

    /**
     * Handles requests for policies that do not exist.
     *
     * HTTP Status: 404 Not Found
     */
    @ExceptionHandler(PolicyNotFoundException.class)
    public ResponseEntity<Map<String, String>> handlePolicyNotFound(
            PolicyNotFoundException exception) {

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(Map.of(
                        "error", "Policy Not Found",
                        "message", exception.getMessage()
                ));
    }

    /**
     * Handles invalid claim lifecycle status transitions.
     *
     * Example:
     * UNDER_REVIEW -> SETTLED is not permitted.
     *
     * HTTP Status: 400 Bad Request
     *
     * @param exception contains details of the invalid transition
     * @return a meaningful error response
     */
    @ExceptionHandler(InvalidClaimStatusTransitionException.class)
    public ResponseEntity<Map<String, String>> handleInvalidClaimStatusTransition(
            InvalidClaimStatusTransitionException exception) {

        // Return HTTP 400 because the requested status change
        // violates the claim lifecycle business rules.
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(Map.of(
                        "error", "Invalid Claim Status Transition",
                        "message", exception.getMessage()
                ));
    }

    /**
     * Handles user-related validation failures.
     *
     * Examples:
     * 1. User does not exist.
     * 2. User account is inactive.
     * 3. User does not have the ADJUSTER role.
     *
     * HTTP Status: 400 Bad Request
     */
    @ExceptionHandler(UserValidationException.class)
    public ResponseEntity<Map<String, String>> handleUserValidation(
            UserValidationException exception) {

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(Map.of(
                        "error", "User Validation Failed",
                        "message", exception.getMessage()
                ));
    }
}
