
package com.motorinsurance.user.repository;

import com.motorinsurance.user.entity.User;
import com.motorinsurance.user.enums.UserRole;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repository for performing database operations on User entities.
 *
 * Spring Data JPA automatically provides common CRUD operations
 * such as save(), findById(), findAll(), and deleteById().
 */
@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    /**
     * Retrieves all active adjusters that have a non‑null full name.
     * The service layer will further filter out blank names.
     */
    List<User> findByRoleAndActiveAndFullNameIsNotNull(UserRole role, Boolean active);


    /**
     * Finds a user using their unique email address.
     *
     * Spring Data JPA automatically generates the query
     * based on the method name.
     *
     * @param email user's email address
     * @return matching user, if one exists
     */
    Optional<User> findByEmail(String email);

    /**
     * Checks whether an email address is already registered.
     *
     * @param email email address to check
     * @return true if the email already exists
     */
    boolean existsByEmail(String email);
}
