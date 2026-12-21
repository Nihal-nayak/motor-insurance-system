package com.motorinsurance.policy.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Represents a registered vehicle associated with an insurance customer.
 * Maps to the MySQL vehicles table.
 *
 * Foreign-key relationships:
 * customers.user_id -> users.id
 * vehicles.customer_id -> customers.id
 * policies.vehicle_id -> vehicles.id
 */
@Entity
@Table(name = "vehicles")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Vehicle {

    /** Database-generated primary key for the vehicle record. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** ID of the customer who owns this vehicle (references customers.id). */
    @Column(name = "customer_id", nullable = false)
    private Long customerId;

    /** Vehicle registration / license plate number. */
    @Column(name = "registration_number", nullable = false, length = 30)
    private String registrationNumber;

    /** Vehicle manufacturer (e.g. Hyundai, Honda, Maruti Suzuki). */
    @Column(name = "make", nullable = false, length = 80)
    private String make;

    /** Vehicle model name (e.g. i20, City, Swift). */
    @Column(name = "model", nullable = false, length = 80)
    private String model;

    /** Year of vehicle manufacture. */
    @Column(name = "manufacture_year")
    private Short manufactureYear;

    /** Timestamp when the vehicle record was created. */
    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    /** Custom builder methods to allow either Short or Integer for manufactureYear. */
    public static class VehicleBuilder {
        public VehicleBuilder manufactureYear(Integer year) {
            this.manufactureYear = year != null ? year.shortValue() : null;
            return this;
        }

        public VehicleBuilder manufactureYear(Short year) {
            this.manufactureYear = year;
            return this;
        }
    }
}
