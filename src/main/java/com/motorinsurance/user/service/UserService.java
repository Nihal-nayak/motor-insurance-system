
package com.motorinsurance.user.service;

import com.motorinsurance.user.entity.User;
import com.motorinsurance.user.enums.UserRole;
import com.motorinsurance.user.exception.UserValidationException;
import com.motorinsurance.user.repository.UserRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service responsible for user-related business operations.
 *
 * Currently, this service validates whether a user is eligible
 * to act as an insurance adjuster.
 */
@Service
@RequiredArgsConstructor
public class UserService {

    // Repository used to retrieve user records from MySQL.
    private final UserRepository userRepository;

    /**
     * Finds and validates an active insurance adjuster.
     *
     * A user is eligible for adjuster assignment only when:
     * 1. The user exists in the database.
     * 2. The user's account is active.
     * 3. The user has the ADJUSTER role.
     *
     * @param userId unique identifier of the adjuster
     * @return validated adjuster User entity
     * @throws UserValidationException if any validation fails
     */
    @Transactional(readOnly = true)
    public User getActiveAdjuster(Long userId) {

        // Step 1: Find the user using their database ID.
        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new UserValidationException(
                                "User not found with ID: " + userId
                        )
                );

        // Step 2: Ensure that the user's account is active.
        if (!Boolean.TRUE.equals(user.getActive())) {

            throw new UserValidationException(
                    "User account is inactive with ID: " + userId
            );
        }

        // Step 3: Ensure that the user has the ADJUSTER role.
        if (user.getRole() != UserRole.ADJUSTER) {

            throw new UserValidationException(
                    "User is not an authorized adjuster. User ID: " + userId
            );
        }

        // Return the user only after all validation checks pass.
        return user;
    }
}
