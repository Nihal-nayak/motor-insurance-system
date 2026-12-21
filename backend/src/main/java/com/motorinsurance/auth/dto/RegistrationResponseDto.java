package com.motorinsurance.auth.dto;

import com.motorinsurance.user.enums.UserRole;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Response payload returned upon successful user registration.
 *
 * Exposes only safe, non-sensitive identity metadata.
 * Never exposes password hashes or internal security credentials.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RegistrationResponseDto {

    // Unique user identifier assigned by the database.
    private Long userId;

    // Registered email address.
    private String email;

    // Assigned role (always POLICYHOLDER for self-registration).
    private UserRole role;

    // Informational message.
    private String message;
}
