
package com.motorinsurance.policy.exception;

/**
 * Indicates that a requested insurance policy could not be found.
 *
 * This exception is thrown by PolicyService when no policy matches
 * the policy number supplied by the client.
 */
public class PolicyNotFoundException extends RuntimeException {

    public PolicyNotFoundException(String policyNumber) {
        super("Policy not found with number: " + policyNumber);
    }
}
