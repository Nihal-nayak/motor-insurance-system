
package com.motorinsurance.claim.exception;

public class ClaimNotFoundException extends RuntimeException {

    public ClaimNotFoundException(String claimNumber) {
        super("Claim not found with number: " + claimNumber);
    }
}
