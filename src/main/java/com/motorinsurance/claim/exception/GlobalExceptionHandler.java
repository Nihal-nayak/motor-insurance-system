
package com.motorinsurance.claim.exception;

import com.motorinsurance.policy.exception.PolicyNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

/**
 * Handles application exceptions centrally and converts them into
 * consistent HTTP error responses for API clients.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * Returns HTTP 404 when the requested claim does not exist.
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
     * Returns HTTP 404 when the requested policy does not exist.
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
}
