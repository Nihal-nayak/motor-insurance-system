
package com.motorinsurance.policy.repository;

import com.motorinsurance.policy.entity.Policy;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * Provides database operations for insurance policies.
 *
 * Spring Data JPA automatically implements this interface,
 * so we don't need to write SQL for these basic queries.
 */
public interface PolicyRepository extends JpaRepository<Policy, Long> {

    /**
     * Finds a policy using its unique policy number.
     *
     * Example: POL-1001
     *
     * @param policyNumber unique reference of the policy
     * @return the matching policy, or an empty Optional if not found
     */
    Optional<Policy> findByPolicyNumber(String policyNumber);

    /**
     * Finds all policies owned by a specific customer.
     *
     * @param customerId ID of the customer
     * @return list of policies belonging to the customer
     */
    List<Policy> findByCustomerId(Long customerId);

    /**
     * Finds an active or specific status policy for a given vehicle.
     *
     * @param vehicleId ID of the vehicle
     * @param status policy status (e.g. ACTIVE)
     * @return optional policy matching vehicle and status
     */
    Optional<Policy> findByVehicleIdAndStatus(Long vehicleId, String status);

    /**
     * Checks if a policy with the given status exists for a vehicle.
     *
     * @param vehicleId ID of the vehicle
     * @param status policy status (e.g. ACTIVE)
     * @return true if matching policy exists
     */
    boolean existsByVehicleIdAndStatus(Long vehicleId, String status);
}
