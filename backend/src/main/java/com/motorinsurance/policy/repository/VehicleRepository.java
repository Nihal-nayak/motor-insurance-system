package com.motorinsurance.policy.repository;

import com.motorinsurance.policy.entity.Vehicle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository interface for managing Vehicle persistence in MySQL.
 * Maps to the vehicles table.
 */
@Repository
public interface VehicleRepository extends JpaRepository<Vehicle, Long> {

    /**
     * Finds all vehicles registered to a specific customer ID.
     *
     * @param customerId ID of the customer (references customers.id)
     * @return list of vehicles owned by the customer
     */
    List<Vehicle> findByCustomerId(Long customerId);

    /**
     * Finds a vehicle by ID and customer ID to verify ownership.
     *
     * @param id vehicle ID
     * @param customerId customer ID
     * @return Optional containing the Vehicle if found and owned by the customer
     */
    Optional<Vehicle> findByIdAndCustomerId(Long id, Long customerId);

    /**
     * Finds a vehicle by registration number.
     *
     * @param registrationNumber registration number
     * @return Optional containing the Vehicle if found
     */
    Optional<Vehicle> findByRegistrationNumber(String registrationNumber);
}
