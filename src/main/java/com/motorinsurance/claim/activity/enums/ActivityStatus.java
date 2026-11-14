
package com.motorinsurance.claim.activity.enums;

/**
 * Defines the possible statuses of a claim activity.
 *
 * These statuses indicate the progress of tasks
 * assigned during claim investigation.
 */
public enum ActivityStatus {

    // Activity has been created but work has not started.
    PENDING,

    // Adjuster is currently working on the activity.
    IN_PROGRESS,

    // Activity has been successfully completed.
    COMPLETED,

    // Activity is no longer required.
    CANCELLED
}
