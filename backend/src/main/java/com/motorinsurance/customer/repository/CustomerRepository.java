package com.motorinsurance.customer.repository;

import com.motorinsurance.customer.entity.Customer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Provides database operations for Customer entities.
 */
@Repository
public interface CustomerRepository extends JpaRepository<Customer, Long> {

    /**
     * Resolves the customer profile associated with the authenticated user ID.
     *
     * @param userId user ID from the users table
     * @return matching Customer if present, empty Optional otherwise
     */
    Optional<Customer> findByUserId(Long userId);
}
