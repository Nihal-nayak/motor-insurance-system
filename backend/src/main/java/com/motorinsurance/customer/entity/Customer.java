package com.motorinsurance.customer.entity;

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

/**
 * Represents a customer profile linked to a user account.
 * Maps to the MySQL customers table.
 *
 * Foreign-key relationships:
 * customers.user_id -> users.id
 * policies.customer_id -> customers.id
 * vehicles.customer_id -> customers.id
 */
@Entity
@Table(name = "customers")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Customer {

    /** Database-generated primary key for the customer record. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** ID of the user account associated with this customer profile. */
    @Column(name = "user_id", nullable = false)
    private Long userId;

    /** Full legal name of the customer. */
    @Column(name = "full_name")
    private String fullName;

    /** Primary contact phone number. */
    @Column(name = "phone")
    private String phone;
}
