
package com.motorinsurance.claim.exception;

import com.motorinsurance.auth.exception.DuplicateEmailException;
import com.motorinsurance.policy.exception.DuplicatePolicyException;
import com.motorinsurance.policy.exception.DuplicateVehicleException;
import com.motorinsurance.policy.exception.InvalidCoverageException;
import com.motorinsurance.policy.exception.PaymentFailedException;
import com.motorinsurance.policy.exception.PolicyNotFoundException;
import com.motorinsurance.policy.exception.VehicleNotFoundException;

import com.motorinsurance.user.exception.UserValidationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.util.HashMap;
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

    /**
     * Handles uploads rejected by the servlet multipart size limit.
     *
     * HTTP Status: 413 Payload Too Large
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, String>> handleMaxUploadSize(
            MaxUploadSizeExceededException exception) {

        return ResponseEntity
                .status(HttpStatus.PAYLOAD_TOO_LARGE)
                .body(Map.of(
                        "error", "File Too Large",
                        "message", "Evidence file must not exceed 10 MB"
                ));
    }

    /**
     * Handles bad credentials during authentication (wrong password or unknown user).
     *
     * HTTP Status: 401 Unauthorized
     */
    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<Map<String, String>> handleBadCredentials(
            BadCredentialsException exception) {

        return ResponseEntity
                .status(HttpStatus.UNAUTHORIZED)
                .body(Map.of(
                        "error", "Unauthorized",
                        "message", "Invalid email or password"
                ));
    }

    /**
     * Handles authentication attempts for disabled/inactive user accounts.
     *
     * HTTP Status: 403 Forbidden
     */
    @ExceptionHandler(DisabledException.class)
    public ResponseEntity<Map<String, String>> handleDisabled(
            DisabledException exception) {

        return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .body(Map.of(
                        "error", "Account Disabled",
                        "message", "User account is inactive"
                ));
    }

    /**
     * Handles username/email not found during authentication.
     *
     * HTTP Status: 401 Unauthorized
     */
    @ExceptionHandler(UsernameNotFoundException.class)
    public ResponseEntity<Map<String, String>> handleUsernameNotFound(
            UsernameNotFoundException exception) {

        return ResponseEntity
                .status(HttpStatus.UNAUTHORIZED)
                .body(Map.of(
                        "error", "Unauthorized",
                        "message", "Invalid email or password"
                ));
    }

    /**
     * Handles access denied failures from role-based method security checks.
     *
     * HTTP Status: 403 Forbidden
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, String>> handleAccessDenied(
            AccessDeniedException exception) {

        return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .body(Map.of(
                        "error", "Forbidden",
                        "message", "Access denied: insufficient permissions"
                ));
    }

    /**
     * Handles requests for vehicles that do not exist or have invalid IDs.
     *
     * HTTP Status: 404 Not Found
     */
    @ExceptionHandler(VehicleNotFoundException.class)
    public ResponseEntity<Map<String, String>> handleVehicleNotFound(
            VehicleNotFoundException exception) {

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(Map.of(
                        "error", "Vehicle Not Found",
                        "message", exception.getMessage()
                ));
    }

    /**
     * Handles requests with invalid or unsupported coverage selection.
     *
     * HTTP Status: 400 Bad Request
     */
    @ExceptionHandler(InvalidCoverageException.class)
    public ResponseEntity<Map<String, String>> handleInvalidCoverage(
            InvalidCoverageException exception) {

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(Map.of(
                        "error", "Invalid Coverage Selection",
                        "message", exception.getMessage()
                ));
    }

    /**
     * Handles simulated payment authorization failures.
     *
     * HTTP Status: 400 Bad Request
     */
    @ExceptionHandler(PaymentFailedException.class)
    public ResponseEntity<Map<String, String>> handlePaymentFailed(
            PaymentFailedException exception) {

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(Map.of(
                        "error", "Simulated Payment Failed",
                        "message", exception.getMessage()
                ));
    }

    /**
     * Handles attempts to purchase duplicate active policies for the same vehicle.
     *
     * HTTP Status: 409 Conflict
     */
    @ExceptionHandler(DuplicatePolicyException.class)
    public ResponseEntity<Map<String, String>> handleDuplicatePolicy(
            DuplicatePolicyException exception) {

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(Map.of(
                        "error", "Duplicate Policy",
                        "message", exception.getMessage()
                ));
    }

    /**
     * Handles attempts to register with an email that already exists.
     *
     * HTTP Status: 409 Conflict
     */
    @ExceptionHandler(DuplicateEmailException.class)
    public ResponseEntity<Map<String, String>> handleDuplicateEmail(
            DuplicateEmailException exception) {

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(Map.of(
                        "error", "Duplicate Email",
                        "message", exception.getMessage()
                ));
    }

    /**
     * Handles attempts to register duplicate vehicles with the same registration number.
     *
     * HTTP Status: 409 Conflict
     */
    @ExceptionHandler(DuplicateVehicleException.class)
    public ResponseEntity<Map<String, String>> handleDuplicateVehicle(
            DuplicateVehicleException exception) {

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(Map.of(
                        "error", "Duplicate Vehicle",
                        "message", exception.getMessage()
                ));
    }

    /**
     * Handles bean validation errors from @Valid annotated request bodies.
     *
     * HTTP Status: 400 Bad Request
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidationErrors(
            MethodArgumentNotValidException exception) {

        Map<String, String> fieldErrors = new HashMap<>();
        exception.getBindingResult().getFieldErrors().forEach(error ->
                fieldErrors.put(error.getField(), error.getDefaultMessage())
        );

        Map<String, Object> response = new HashMap<>();
        response.put("error", "Validation Failed");
        response.put("errors", fieldErrors);

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(response);
    }
}
