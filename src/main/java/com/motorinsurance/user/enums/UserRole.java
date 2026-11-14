
package com.motorinsurance.user.enums;

/**
 * Defines the roles available in the Motor Insurance application.
 *
 * These enum values must match the role values stored
 * in the MySQL users table.
 */
public enum UserRole {

    // Policyholder who purchases insurance and registers claims.
    POLICYHOLDER,

    // Insurance adjuster who investigates and reviews claims.
    ADJUSTER,

    // Administrator who manages users and system operations.
    ADMIN
}
