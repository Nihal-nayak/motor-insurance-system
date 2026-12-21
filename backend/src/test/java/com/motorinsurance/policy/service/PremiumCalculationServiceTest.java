package com.motorinsurance.policy.service;

import com.motorinsurance.policy.dto.QuoteResponseDto;
import com.motorinsurance.policy.dto.VehicleResponseDto;
import com.motorinsurance.policy.exception.InvalidCoverageException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class PremiumCalculationServiceTest {

    private PremiumCalculationService calculationService;
    private VehicleResponseDto standardVehicle;

    @BeforeEach
    void setUp() {
        calculationService = new PremiumCalculationService();
        standardVehicle = VehicleResponseDto.builder()
                .vehicleId(1L)
                .ownerCustomerId(1L)
                .registrationNumber("KA-01-AB-1234")
                .make("Honda")
                .model("City")
                .year(LocalDate.now().getYear() - 2) // 2 years old
                .defaultInsuredDeclaredValue(BigDecimal.valueOf(500000.00))
                .fuelType("PETROL")
                .build();
    }

    @Test
    @DisplayName("THIRD_PARTY coverage should calculate statutory fixed premium plus 18% GST")
    void shouldCalculateThirdPartyQuoteAccurately() {
        QuoteResponseDto quote = calculationService.calculateQuote(standardVehicle, "THIRD_PARTY", null);

        assertNotNull(quote);
        assertEquals("THIRD_PARTY", quote.getCoverageType());
        assertEquals(BigDecimal.valueOf(2500.00).setScale(2, RoundingMode.HALF_UP), quote.getBasePremium());
        assertEquals(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP), quote.getCoverageRatePercent());
        assertEquals(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP), quote.getDiscountAmount());
        assertEquals(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP), quote.getLoadingAmount());

        // Net = 2500.00, GST 18% = 450.00, Final = 2950.00
        assertEquals(BigDecimal.valueOf(2500.00).setScale(2, RoundingMode.HALF_UP), quote.getNetPremium());
        assertEquals(BigDecimal.valueOf(450.00).setScale(2, RoundingMode.HALF_UP), quote.getGstAmount());
        assertEquals(BigDecimal.valueOf(2950.00).setScale(2, RoundingMode.HALF_UP), quote.getFinalPremium());
        assertEquals(BigDecimal.valueOf(1500000.00).setScale(2, RoundingMode.HALF_UP), quote.getCoverageLimit());
        assertEquals(BigDecimal.valueOf(1000.00).setScale(2, RoundingMode.HALF_UP), quote.getDeductibleAmount());
    }

    @Test
    @DisplayName("COMPREHENSIVE coverage should calculate base, 2.5% rate on IDV, 10% discount on OD, and 18% GST")
    void shouldCalculateComprehensiveQuoteAccurately() {
        QuoteResponseDto quote = calculationService.calculateQuote(standardVehicle, "COMPREHENSIVE", BigDecimal.valueOf(500000.00));

        assertNotNull(quote);
        assertEquals("COMPREHENSIVE", quote.getCoverageType());
        assertEquals(BigDecimal.valueOf(3500.00).setScale(2, RoundingMode.HALF_UP), quote.getBasePremium());
        assertEquals(BigDecimal.valueOf(2.50).setScale(2, RoundingMode.HALF_UP), quote.getCoverageRatePercent());

        // OD = 500,000 * 2.5% = 12,500.00
        // Discount 10% of OD = 1,250.00
        // Loading = 0.00 (vehicle age 2 <= 5)
        // Net = 3,500 + 12,500 - 1,250 = 14,750.00
        // GST 18% = 14,750 * 0.18 = 2,655.00
        // Final = 14,750 + 2,655 = 17,405.00
        assertEquals(BigDecimal.valueOf(1250.00).setScale(2, RoundingMode.HALF_UP), quote.getDiscountAmount());
        assertEquals(BigDecimal.valueOf(0.00).setScale(2, RoundingMode.HALF_UP), quote.getLoadingAmount());
        assertEquals(BigDecimal.valueOf(14750.00).setScale(2, RoundingMode.HALF_UP), quote.getNetPremium());
        assertEquals(BigDecimal.valueOf(2655.00).setScale(2, RoundingMode.HALF_UP), quote.getGstAmount());
        assertEquals(BigDecimal.valueOf(17405.00).setScale(2, RoundingMode.HALF_UP), quote.getFinalPremium());
        assertEquals(BigDecimal.valueOf(500000.00).setScale(2, RoundingMode.HALF_UP), quote.getCoverageLimit());
        assertEquals(BigDecimal.valueOf(2000.00).setScale(2, RoundingMode.HALF_UP), quote.getDeductibleAmount());
    }

    @Test
    @DisplayName("Should apply risk loading for vehicles older than 5 years")
    void shouldApplyLoadingForVehiclesOlderThanFiveYears() {
        VehicleResponseDto oldVehicle = VehicleResponseDto.builder()
                .vehicleId(2L)
                .ownerCustomerId(1L)
                .registrationNumber("KA-05-CD-5678")
                .make("Hyundai")
                .model("Creta")
                .year(LocalDate.now().getYear() - 7) // 7 years old (> 5)
                .defaultInsuredDeclaredValue(BigDecimal.valueOf(500000.00))
                .fuelType("DIESEL")
                .build();

        QuoteResponseDto quote = calculationService.calculateQuote(oldVehicle, "COMPREHENSIVE", BigDecimal.valueOf(500000.00));

        // Loading = 500.00 for Comprehensive
        assertEquals(BigDecimal.valueOf(500.00).setScale(2, RoundingMode.HALF_UP), quote.getLoadingAmount());
        // Net = 14,750 + 500 = 15,250.00
        // GST = 15,250 * 0.18 = 2,745.00
        // Final = 15,250 + 2,745 = 17,995.00
        assertEquals(BigDecimal.valueOf(15250.00).setScale(2, RoundingMode.HALF_UP), quote.getNetPremium());
        assertEquals(BigDecimal.valueOf(2745.00).setScale(2, RoundingMode.HALF_UP), quote.getGstAmount());
        assertEquals(BigDecimal.valueOf(17995.00).setScale(2, RoundingMode.HALF_UP), quote.getFinalPremium());
    }

    @Test
    @DisplayName("COLLISION coverage should calculate base ₹2,000, 1.8% rate, and 5% discount")
    void shouldCalculateCollisionQuoteAccurately() {
        QuoteResponseDto quote = calculationService.calculateQuote(standardVehicle, "COLLISION", BigDecimal.valueOf(400000.00));

        // Base = 2000.00
        // OD = 400,000 * 1.8% = 7,200.00
        // Discount 5% = 360.00
        // Net = 2000 + 7200 - 360 = 8,840.00
        // GST 18% = 8,840 * 0.18 = 1,591.20
        // Final = 8,840 + 1,591.20 = 10,431.20
        assertEquals(BigDecimal.valueOf(2000.00).setScale(2, RoundingMode.HALF_UP), quote.getBasePremium());
        assertEquals(BigDecimal.valueOf(360.00).setScale(2, RoundingMode.HALF_UP), quote.getDiscountAmount());
        assertEquals(BigDecimal.valueOf(8840.00).setScale(2, RoundingMode.HALF_UP), quote.getNetPremium());
        assertEquals(BigDecimal.valueOf(1591.20).setScale(2, RoundingMode.HALF_UP), quote.getGstAmount());
        assertEquals(BigDecimal.valueOf(10431.20).setScale(2, RoundingMode.HALF_UP), quote.getFinalPremium());
    }

    @Test
    @DisplayName("ZERO_DEPRECIATION coverage should calculate base ₹4,500, 3.2% rate, and 10% discount")
    void shouldCalculateZeroDepreciationQuoteAccurately() {
        QuoteResponseDto quote = calculationService.calculateQuote(standardVehicle, "ZERO_DEPRECIATION", BigDecimal.valueOf(600000.00));

        // Base = 4500.00
        // OD = 600,000 * 3.2% = 19,200.00
        // Discount 10% = 1,920.00
        // Net = 4500 + 19,200 - 1,920 = 21,780.00
        // GST 18% = 21,780 * 0.18 = 3,920.40
        // Final = 21,780 + 3,920.40 = 25,700.40
        assertEquals(BigDecimal.valueOf(4500.00).setScale(2, RoundingMode.HALF_UP), quote.getBasePremium());
        assertEquals(BigDecimal.valueOf(21780.00).setScale(2, RoundingMode.HALF_UP), quote.getNetPremium());
        assertEquals(BigDecimal.valueOf(3920.40).setScale(2, RoundingMode.HALF_UP), quote.getGstAmount());
        assertEquals(BigDecimal.valueOf(25700.40).setScale(2, RoundingMode.HALF_UP), quote.getFinalPremium());
    }

    @Test
    @DisplayName("Should throw InvalidCoverageException for null, blank, or unsupported coverage type")
    void shouldThrowInvalidCoverageExceptionForInvalidCoverage() {
        assertThrows(InvalidCoverageException.class, () -> calculationService.calculateQuote(standardVehicle, null, null));
        assertThrows(InvalidCoverageException.class, () -> calculationService.calculateQuote(standardVehicle, "   ", null));
        assertThrows(InvalidCoverageException.class, () -> calculationService.calculateQuote(standardVehicle, "VIP_UNLIMITED", null));
    }

    @Test
    @DisplayName("Should throw InvalidCoverageException for zero or negative custom IDV")
    void shouldThrowInvalidCoverageExceptionForNegativeIdv() {
        assertThrows(InvalidCoverageException.class, () -> calculationService.calculateQuote(standardVehicle, "COMPREHENSIVE", BigDecimal.ZERO));
        assertThrows(InvalidCoverageException.class, () -> calculationService.calculateQuote(standardVehicle, "COMPREHENSIVE", BigDecimal.valueOf(-5000)));
    }
}
