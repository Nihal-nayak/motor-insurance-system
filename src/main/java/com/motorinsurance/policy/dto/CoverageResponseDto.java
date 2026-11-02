
package com.motorinsurance.policy.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Represents insurance coverage information exposed through the REST API.
 *
 * Keeps the API response separate from the internal Coverage entity.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CoverageResponseDto {

    private Long id;

    private Long policyId;

    private String coverageType;

    /** Maximum amount payable under this coverage. */
    private BigDecimal limitAmount;

    /** Amount payable by the policyholder as a deductible. */
    private BigDecimal deductibleAmount;

    /** JSON-formatted list of coverage exclusions. */
    private String exclusionsJson;
}
