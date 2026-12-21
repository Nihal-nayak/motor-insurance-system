package com.motorinsurance.auth.dto;

import com.motorinsurance.user.enums.UserRole;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Response payload returned upon successful authentication.
 *
 * Exposes only safe, non-sensitive identity metadata.
 * Does not expose password hashes or internal security credentials.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoginResponseDto {

    // Unique user identifier
    private Long userId;

    // Authenticated user's email address
    private String email;

    // Predefined role (POLICYHOLDER, ADJUSTER, ADMIN)
    private UserRole role;

    // Signed JWT access token
    private String accessToken;

    // Token type scheme (defaults to Bearer)
    @Builder.Default
    private String tokenType = "Bearer";

    // Token validity lifetime in seconds
    private Long expiresIn;

    // Informational message
    private String message;
}
