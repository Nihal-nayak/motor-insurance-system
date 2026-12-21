
package com.motorinsurance.user.service;

import com.motorinsurance.user.dto.AdjusterSummaryDto;
import com.motorinsurance.user.entity.User;
import com.motorinsurance.user.enums.UserRole;
import com.motorinsurance.user.exception.UserValidationException;
import com.motorinsurance.user.repository.UserRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.stream.Collectors;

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

    /**
     * Finds and validates that a user is an active adjuster or administrator
     * authorized to trigger or review damage assessments.
     *
     * @param userId unique identifier of the user
     * @return validated assessor User entity
     * @throws ResponseStatusException 404 if user not found, 403 if inactive or unauthorized role
     */
    @Transactional(readOnly = true)
    public User getAuthorizedAssessor(Long userId) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found with ID: " + userId
                ));

        if (!Boolean.TRUE.equals(user.getActive())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "User account is inactive with ID: " + userId
            );
        }

        if (user.getRole() != UserRole.ADJUSTER && user.getRole() != UserRole.ADMIN) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "User is not authorized to perform damage assessment. Required role: ADJUSTER or ADMIN. Current role: "
                            + user.getRole()
            );
        }

        return user;
    }

    /**
     * Retrieves all active adjusters who have a non-null, non-blank full name.
     * Used exclusively by administrators to assign claims to certified adjusters.
     *
     * Criteria:
     * - Role is ADJUSTER
     * - Account is active (active == true)
     * - fullName is non-null and not blank
     *
     * @return list of AdjusterSummaryDto containing id and fullName
     */
    @Transactional(readOnly = true)
    public List<AdjusterSummaryDto> getActiveAdjusters() {
        List<User> adjusters = userRepository.findByRoleAndActiveAndFullNameIsNotNull(
                UserRole.ADJUSTER,
                true
        );

        return adjusters.stream()
                .filter(u -> u.getFullName() != null && !u.getFullName().trim().isEmpty())
                .map(u -> AdjusterSummaryDto.builder()
                        .id(u.getId())
                        .fullName(u.getFullName().trim())
                        .build())
                .collect(Collectors.toList());
    }
}
