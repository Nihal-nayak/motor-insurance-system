
package com.motorinsurance.user.entity;

import com.motorinsurance.user.enums.UserRole;
import jakarta.persistence.*;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * Represents a user in the Motor Insurance application.
 *
 * A user can have different roles, such as CUSTOMER,
 * ADJUSTER, or ADMIN.
 *
 * This entity maps directly to the existing MySQL users table.
 */
@Entity
@Table(name = "users")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class User {

    // Unique identifier generated automatically by MySQL.
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // User's email address. Each email must be unique.
    @Column(nullable = false, unique = true, length = 255)
    private String email;

    // Stores the hashed password, never the plain-text password.
    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    // Defines the user's application role.
    // Example: CUSTOMER, ADJUSTER, ADMIN.
    // Defines the user's role using the predefined UserRole enum.
// EnumType.STRING stores values such as "ADJUSTER" in MySQL.
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private UserRole role;

    // Indicates whether the user account is active.
    @Column(nullable = false)
    @Builder.Default
    private Boolean active = true;

    /**
     * Full name of the user, used for display purposes.
     * May be null for accounts that do not need a display name.
     */
    @Column(name = "full_name", length = 150)
    private String fullName;

    // Automatically records when the user account is created.
    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // Automatically records when the user account is updated.
    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
