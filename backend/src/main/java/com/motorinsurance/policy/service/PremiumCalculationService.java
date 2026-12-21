package com.motorinsurance.policy.service;

import com.motorinsurance.policy.dto.QuoteResponseDto;
import com.motorinsurance.policy.dto.VehicleResponseDto;
import com.motorinsurance.policy.exception.InvalidCoverageException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Service calculating motor insurance premiums on the backend.
 *
 * Transparent Pricing Model:
 * 1. Base Premium: Mandatory fixed baseline for policy administration.
 * 2. Own Damage (OD) Component: Proportional to Insured Declared Value (IDV) and coverage tier risk.
 * 3. Discount: Online purchase / low-risk deduction on the OD component.
 * 4. Loading: Additional surcharge for vehicles older than 5 years.
 * 5. Net Premium: Base + OD - Discount + Loading.
 * 6. Goods and Services Tax (GST): 18% statutory tax on Net Premium.
 * 7. Final Premium: Net Premium + GST.
 *
 * All figures are strictly recalculated on the backend to prevent frontend tampering.
 */
@Service
public class PremiumCalculationService {

    public static final BigDecimal GST_RATE = BigDecimal.valueOf(0.18);
    public static final String CURRENCY_CODE = "INR";

    /**
     * Computes the complete quote and pricing breakdown for a vehicle and coverage selection.
     *
     * @param vehicle vehicle details
     * @param coverageType selected coverage tier
     * @param customIdv optional custom Insured Declared Value
     * @return fully populated QuoteResponseDto
     */
    public QuoteResponseDto calculateQuote(
            VehicleResponseDto vehicle,
            String coverageType,
            BigDecimal customIdv) {

        if (coverageType == null || coverageType.isBlank()) {
            throw new InvalidCoverageException("Coverage type is required");
        }

        String normalizedCoverage = coverageType.trim().toUpperCase();

        // Insured Declared Value (IDV) resolution
        BigDecimal idv;
        if (customIdv != null) {
            if (customIdv.compareTo(BigDecimal.ZERO) <= 0) {
                throw new InvalidCoverageException("Insured Declared Value must be greater than zero");
            }
            idv = customIdv.setScale(2, RoundingMode.HALF_UP);
        } else if (vehicle.getDefaultInsuredDeclaredValue() != null) {
            idv = vehicle.getDefaultInsuredDeclaredValue().setScale(2, RoundingMode.HALF_UP);
        } else {
            idv = BigDecimal.valueOf(500000.00).setScale(2, RoundingMode.HALF_UP);
        }

        BigDecimal basePremium;
        BigDecimal ratePercent;
        BigDecimal discountRate;
        BigDecimal coverageLimit;
        BigDecimal deductible;
        BigDecimal loadingAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        int currentYear = LocalDate.now().getYear();
        int vehicleYear = vehicle.getYear() != null ? vehicle.getYear() : currentYear;
        int vehicleAge = Math.max(0, currentYear - vehicleYear);

        switch (normalizedCoverage) {
            case "THIRD_PARTY" -> {
                // Statutory third-party bodily injury and property liability
                basePremium = BigDecimal.valueOf(2500.00);
                ratePercent = BigDecimal.ZERO;
                discountRate = BigDecimal.ZERO;
                coverageLimit = BigDecimal.valueOf(1500000.00);
                deductible = BigDecimal.valueOf(1000.00);
            }
            case "COMPREHENSIVE" -> {
                // Comprehensive protection: Own damage + Third Party liability
                basePremium = BigDecimal.valueOf(3500.00);
                ratePercent = BigDecimal.valueOf(2.50); // 2.5% of IDV
                discountRate = BigDecimal.valueOf(0.10); // 10% discount on OD
                coverageLimit = idv;
                deductible = BigDecimal.valueOf(2000.00);
                if (vehicleAge > 5) {
                    loadingAmount = BigDecimal.valueOf(500.00);
                }
            }
            case "COLLISION", "OWN_DAMAGE" -> {
                // Own damage standalone cover
                basePremium = BigDecimal.valueOf(2000.00);
                ratePercent = BigDecimal.valueOf(1.80); // 1.8% of IDV
                discountRate = BigDecimal.valueOf(0.05); // 5% discount on OD
                coverageLimit = idv;
                deductible = BigDecimal.valueOf(1500.00);
                if (vehicleAge > 5) {
                    loadingAmount = BigDecimal.valueOf(400.00);
                }
            }
            case "ZERO_DEPRECIATION" -> {
                // Comprehensive with nil depreciation add-on
                basePremium = BigDecimal.valueOf(4500.00);
                ratePercent = BigDecimal.valueOf(3.20); // 3.2% of IDV
                discountRate = BigDecimal.valueOf(0.10); // 10% discount on OD
                coverageLimit = idv;
                deductible = BigDecimal.valueOf(1000.00);
                if (vehicleAge > 5) {
                    loadingAmount = BigDecimal.valueOf(600.00);
                }
            }
            default -> throw new InvalidCoverageException(
                    "Unsupported coverage type: " + coverageType
                            + ". Supported types: THIRD_PARTY, COMPREHENSIVE, COLLISION, OWN_DAMAGE, ZERO_DEPRECIATION"
            );
        }

        // Financial Math
        BigDecimal rateDecimal = ratePercent.divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP);
        BigDecimal ownDamageComponent = idv.multiply(rateDecimal).setScale(2, RoundingMode.HALF_UP);
        BigDecimal discountAmount = ownDamageComponent.multiply(discountRate).setScale(2, RoundingMode.HALF_UP);

        BigDecimal netPremium = basePremium
                .add(ownDamageComponent)
                .subtract(discountAmount)
                .add(loadingAmount)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal gstAmount = netPremium.multiply(GST_RATE).setScale(2, RoundingMode.HALF_UP);
        BigDecimal finalPremium = netPremium.add(gstAmount).setScale(2, RoundingMode.HALF_UP);

        String quoteId = "QTE-" + currentYear + "-"
                + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expiresAt = now.plusDays(30);

        return QuoteResponseDto.builder()
                .quoteId(quoteId)
                .customerId(vehicle.getOwnerCustomerId())
                .vehicleId(vehicle.getVehicleId())
                .vehicleRegistrationNumber(vehicle.getRegistrationNumber())
                .vehicleMake(vehicle.getMake())
                .vehicleModel(vehicle.getModel())
                .vehicleYear(vehicle.getYear())
                .coverageType(normalizedCoverage)
                .insuredDeclaredValue(idv)
                .basePremium(basePremium.setScale(2, RoundingMode.HALF_UP))
                .coverageRatePercent(ratePercent.setScale(2, RoundingMode.HALF_UP))
                .loadingAmount(loadingAmount.setScale(2, RoundingMode.HALF_UP))
                .discountAmount(discountAmount.setScale(2, RoundingMode.HALF_UP))
                .netPremium(netPremium)
                .gstRatePercent(BigDecimal.valueOf(18.00).setScale(2, RoundingMode.HALF_UP))
                .gstAmount(gstAmount)
                .finalPremium(finalPremium)
                .coverageLimit(coverageLimit.setScale(2, RoundingMode.HALF_UP))
                .deductibleAmount(deductible.setScale(2, RoundingMode.HALF_UP))
                .currencyCode(CURRENCY_CODE)
                .createdAt(now)
                .expiresAt(expiresAt)
                .build();
    }
}
