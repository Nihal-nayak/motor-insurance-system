package com.motorinsurance.claim.security;

import com.motorinsurance.claim.entity.Claim;
import com.motorinsurance.claim.exception.ClaimNotFoundException;
import com.motorinsurance.claim.repository.ClaimRepository;
import com.motorinsurance.customer.entity.Customer;
import com.motorinsurance.customer.repository.CustomerRepository;
import com.motorinsurance.policy.entity.Policy;
import com.motorinsurance.policy.exception.PolicyNotFoundException;
import com.motorinsurance.policy.repository.PolicyRepository;
import com.motorinsurance.security.SecurityUser;
import com.motorinsurance.user.entity.User;
import com.motorinsurance.user.enums.UserRole;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

/**
 * Unit tests for ClaimAuthorizationService.
 *
 * Verifies resource-level authorization across POLICYHOLDER, ADJUSTER, and ADMIN roles,
 * enforcing the corrected customer ownership chain:
 * Authenticated User ID -> Customer.user_id -> Customer.id -> Policy.customer_id -> Claim.policy_id.
 */
@ExtendWith(MockitoExtension.class)
class ClaimAuthorizationServiceTest {

    @Mock
    private ClaimRepository claimRepository;

    @Mock
    private PolicyRepository policyRepository;

    @Mock
    private CustomerRepository customerRepository;

    @InjectMocks
    private ClaimAuthorizationService claimAuthorizationService;

    // Test entities
    private Policy customer1Policy;
    private Policy customer2Policy;
    private Claim customer1ClaimAssignedToAdjuster1;
    private Claim customer1ClaimUnassigned;
    private Claim customer2ClaimAssignedToAdjuster2;

    private Customer customer1;
    private Customer customer2;

    // Users
    private SecurityUser customer1User;
    private SecurityUser customer2User;
    private SecurityUser adjuster1User;
    private SecurityUser adjuster2User;
    private SecurityUser adminUser;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();

        // Customer profiles
        customer1 = Customer.builder()
                .id(10L)
                .userId(10L)
                .fullName("Customer One")
                .build();

        customer2 = Customer.builder()
                .id(20L)
                .userId(20L)
                .fullName("Customer Two")
                .build();

        // Policies (customerId references customers.id)
        customer1Policy = Policy.builder()
                .id(100L)
                .policyNumber("POL-1001")
                .customerId(10L) // Customer 1 id
                .vehicleId(501L)
                .startDate(LocalDate.of(2026, 1, 1))
                .endDate(LocalDate.of(2027, 1, 1))
                .status("ACTIVE")
                .currencyCode("INR")
                .build();

        customer2Policy = Policy.builder()
                .id(200L)
                .policyNumber("POL-2002")
                .customerId(20L) // Customer 2 id
                .vehicleId(502L)
                .startDate(LocalDate.of(2026, 1, 1))
                .endDate(LocalDate.of(2027, 1, 1))
                .status("ACTIVE")
                .currencyCode("INR")
                .build();

        // Claims
        customer1ClaimAssignedToAdjuster1 = Claim.builder()
                .id(1L)
                .claimNumber("CLM-1001")
                .policyId(100L)
                .assignedAdjusterId(101L) // Assigned to Adjuster 1
                .incidentDate(LocalDateTime.now())
                .build();

        customer1ClaimUnassigned = Claim.builder()
                .id(2L)
                .claimNumber("CLM-1002")
                .policyId(100L)
                .assignedAdjusterId(null) // Unassigned
                .incidentDate(LocalDateTime.now())
                .build();

        customer2ClaimAssignedToAdjuster2 = Claim.builder()
                .id(3L)
                .claimNumber("CLM-2002")
                .policyId(200L)
                .assignedAdjusterId(202L) // Assigned to Adjuster 2
                .incidentDate(LocalDateTime.now())
                .build();

        // Users
        customer1User = new SecurityUser(User.builder().id(10L).email("c1@test.com").role(UserRole.POLICYHOLDER).active(true).build());
        customer2User = new SecurityUser(User.builder().id(20L).email("c2@test.com").role(UserRole.POLICYHOLDER).active(true).build());
        adjuster1User = new SecurityUser(User.builder().id(101L).email("a1@test.com").role(UserRole.ADJUSTER).active(true).build());
        adjuster2User = new SecurityUser(User.builder().id(202L).email("a2@test.com").role(UserRole.ADJUSTER).active(true).build());
        adminUser = new SecurityUser(User.builder().id(999L).email("admin@test.com").role(UserRole.ADMIN).active(true).build());
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateAs(SecurityUser user) {
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Nested
    @DisplayName("Customer Claim Ownership Tests")
    class CustomerOwnershipTests {

        @Test
        @DisplayName("1. Customer accesses own claim — allowed")
        void customerAccessesOwnClaim_Allowed() {
            authenticateAs(customer1User);

            when(customerRepository.findByUserId(10L)).thenReturn(Optional.of(customer1));
            when(claimRepository.findByClaimNumber("CLM-1001"))
                    .thenReturn(Optional.of(customer1ClaimAssignedToAdjuster1));
            when(policyRepository.findById(100L))
                    .thenReturn(Optional.of(customer1Policy));

            Claim result = claimAuthorizationService.verifyCanAccessClaim("CLM-1001");

            assertNotNull(result);
            assertEquals("CLM-1001", result.getClaimNumber());
        }

        @Test
        @DisplayName("2. Customer accesses another customer's claim — denied (403 AccessDeniedException)")
        void customerAccessesAnotherCustomerClaim_Denied() {
            authenticateAs(customer1User); // Customer 1 (userId: 10L -> customerId: 10L)

            when(customerRepository.findByUserId(10L)).thenReturn(Optional.of(customer1));
            when(claimRepository.findByClaimNumber("CLM-2002"))
                    .thenReturn(Optional.of(customer2ClaimAssignedToAdjuster2));
            when(policyRepository.findById(200L))
                    .thenReturn(Optional.of(customer2Policy)); // Owned by Customer 2 (customerId: 20L)

            assertThrows(AccessDeniedException.class, () ->
                    claimAuthorizationService.verifyCanAccessClaim("CLM-2002")
            );
        }

        @Test
        @DisplayName("3. Customer uploads evidence to own claim — allowed")
        void customerUploadsEvidenceToOwnClaim_Allowed() {
            authenticateAs(customer1User);

            when(customerRepository.findByUserId(10L)).thenReturn(Optional.of(customer1));
            when(claimRepository.findByClaimNumber("CLM-1001"))
                    .thenReturn(Optional.of(customer1ClaimAssignedToAdjuster1));
            when(policyRepository.findById(100L))
                    .thenReturn(Optional.of(customer1Policy));

            Claim result = claimAuthorizationService.verifyCanUploadEvidence("CLM-1001");
            assertNotNull(result);
        }

        @Test
        @DisplayName("4. Customer uploads evidence to another customer's claim — denied")
        void customerUploadsEvidenceToAnotherCustomerClaim_Denied() {
            authenticateAs(customer1User);

            when(customerRepository.findByUserId(10L)).thenReturn(Optional.of(customer1));
            when(claimRepository.findByClaimNumber("CLM-2002"))
                    .thenReturn(Optional.of(customer2ClaimAssignedToAdjuster2));
            when(policyRepository.findById(200L))
                    .thenReturn(Optional.of(customer2Policy));

            assertThrows(AccessDeniedException.class, () ->
                    claimAuthorizationService.verifyCanUploadEvidence("CLM-2002")
            );
        }

        @Test
        @DisplayName("5. Customer accesses another customer's assessment or management — denied")
        void customerAccessesAnotherCustomerAssessment_Denied() {
            authenticateAs(customer1User);

            when(claimRepository.findByClaimNumber("CLM-2002"))
                    .thenReturn(Optional.of(customer2ClaimAssignedToAdjuster2));

            // Customer cannot manage claims or access another customer's claim assessments
            assertThrows(AccessDeniedException.class, () ->
                    claimAuthorizationService.verifyCanManageClaim("CLM-2002")
            );
        }

        @Test
        @DisplayName("Customer accesses own policy — allowed")
        void customerAccessesOwnPolicy_Allowed() {
            authenticateAs(customer1User);
            when(customerRepository.findByUserId(10L)).thenReturn(Optional.of(customer1));
            when(policyRepository.findByPolicyNumber("POL-1001"))
                    .thenReturn(Optional.of(customer1Policy));

            Policy policy = claimAuthorizationService.verifyCanAccessPolicy("POL-1001");
            assertNotNull(policy);
            assertEquals("POL-1001", policy.getPolicyNumber());
        }

        @Test
        @DisplayName("Customer accesses another customer's policy — denied")
        void customerAccessesAnotherCustomerPolicy_Denied() {
            authenticateAs(customer1User);
            when(customerRepository.findByUserId(10L)).thenReturn(Optional.of(customer1));
            when(policyRepository.findByPolicyNumber("POL-2002"))
                    .thenReturn(Optional.of(customer2Policy));

            assertThrows(AccessDeniedException.class, () ->
                    claimAuthorizationService.verifyCanAccessPolicy("POL-2002")
            );
        }

        @Test
        @DisplayName("Part 5: User ID = 5, Customer ID = 12, Policy.customerId = 12 — allowed")
        void customerWithDifferentUserAndCustomerIds_Allowed() {
            SecurityUser user5 = new SecurityUser(User.builder()
                    .id(5L)
                    .email("user5@test.com")
                    .role(UserRole.POLICYHOLDER)
                    .active(true)
                    .build());
            authenticateAs(user5);

            Customer customer12 = Customer.builder()
                    .id(12L)
                    .userId(5L)
                    .fullName("Customer Twelve")
                    .build();
            when(customerRepository.findByUserId(5L)).thenReturn(Optional.of(customer12));

            Policy policy12 = Policy.builder()
                    .id(300L)
                    .policyNumber("POL-3012")
                    .customerId(12L) // matches customer12.id
                    .build();
            when(policyRepository.findByPolicyNumber("POL-3012")).thenReturn(Optional.of(policy12));

            Policy accessedPolicy = claimAuthorizationService.verifyCanAccessPolicy("POL-3012");
            assertNotNull(accessedPolicy);
            assertEquals(12L, accessedPolicy.getCustomerId());

            // Claim verification
            Claim claim12 = Claim.builder()
                    .id(12L)
                    .claimNumber("CLM-3012")
                    .policyId(300L)
                    .build();
            when(claimRepository.findByClaimNumber("CLM-3012")).thenReturn(Optional.of(claim12));
            when(policyRepository.findById(300L)).thenReturn(Optional.of(policy12));

            Claim accessedClaim = claimAuthorizationService.verifyCanAccessClaim("CLM-3012");
            assertNotNull(accessedClaim);
        }

        @Test
        @DisplayName("Part 5: User ID = 5, Customer ID = 12, Policy.customerId = 13 — denied (403)")
        void customerWithDifferentUserAndCustomerIds_DeniedWhenPolicyBelongsToDifferentCustomer() {
            SecurityUser user5 = new SecurityUser(User.builder()
                    .id(5L)
                    .email("user5@test.com")
                    .role(UserRole.POLICYHOLDER)
                    .active(true)
                    .build());
            authenticateAs(user5);

            Customer customer12 = Customer.builder()
                    .id(12L)
                    .userId(5L)
                    .fullName("Customer Twelve")
                    .build();
            when(customerRepository.findByUserId(5L)).thenReturn(Optional.of(customer12));

            // Policy belongs to customer 13
            Policy policy13 = Policy.builder()
                    .id(400L)
                    .policyNumber("POL-4013")
                    .customerId(13L)
                    .build();
            when(policyRepository.findByPolicyNumber("POL-4013")).thenReturn(Optional.of(policy13));

            assertThrows(AccessDeniedException.class, () ->
                    claimAuthorizationService.verifyCanAccessPolicy("POL-4013")
            );

            // Claim belonging to policy 13
            Claim claim13 = Claim.builder()
                    .id(13L)
                    .claimNumber("CLM-4013")
                    .policyId(400L)
                    .build();
            when(claimRepository.findByClaimNumber("CLM-4013")).thenReturn(Optional.of(claim13));
            when(policyRepository.findById(400L)).thenReturn(Optional.of(policy13));

            assertThrows(AccessDeniedException.class, () ->
                    claimAuthorizationService.verifyCanAccessClaim("CLM-4013")
            );
        }

        @Test
        @DisplayName("Part 5: Policy.customerId = 5 matches User ID 5 but NOT Customer ID 12 — denied (403)")
        void policyMatchingUserIdInsteadOfCustomerId_Denied() {
            SecurityUser user5 = new SecurityUser(User.builder()
                    .id(5L)
                    .email("user5@test.com")
                    .role(UserRole.POLICYHOLDER)
                    .active(true)
                    .build());
            authenticateAs(user5);

            Customer customer12 = Customer.builder()
                    .id(12L)
                    .userId(5L)
                    .fullName("Customer Twelve")
                    .build();
            when(customerRepository.findByUserId(5L)).thenReturn(Optional.of(customer12));

            // Policy belongs to customer 5 (coincidentally equals user ID 5, but not customer 12)
            Policy policy5 = Policy.builder()
                    .id(500L)
                    .policyNumber("POL-5005")
                    .customerId(5L) // NOT customer 12!
                    .build();
            when(policyRepository.findByPolicyNumber("POL-5005")).thenReturn(Optional.of(policy5));

            // The old flawed check (policy.customerId == user.getId()) would have evaluated 5 == 5 -> allowed!
            // The corrected check resolves Customer.id = 12 and checks 5 == 12 -> denied!
            assertThrows(AccessDeniedException.class, () ->
                    claimAuthorizationService.verifyCanAccessPolicy("POL-5005")
            );
        }

        @Test
        @DisplayName("Part 5: Policyholder with no customer profile — denied (403)")
        void customerWithoutProfile_Denied() {
            SecurityUser orphanUser = new SecurityUser(User.builder()
                    .id(99L)
                    .email("orphan@test.com")
                    .role(UserRole.POLICYHOLDER)
                    .active(true)
                    .build());
            authenticateAs(orphanUser);

            when(customerRepository.findByUserId(99L)).thenReturn(Optional.empty());
            when(policyRepository.findByPolicyNumber("POL-1001")).thenReturn(Optional.of(customer1Policy));

            AccessDeniedException ex = assertThrows(AccessDeniedException.class, () ->
                    claimAuthorizationService.verifyCanAccessPolicy("POL-1001")
            );
            assertTrue(ex.getMessage().contains("No customer profile found"));
        }
    }

    @Nested
    @DisplayName("Adjuster Assignment Isolation Tests")
    class AdjusterAssignmentTests {

        @Test
        @DisplayName("6. Adjuster accesses assigned claim — allowed")
        void adjusterAccessesAssignedClaim_Allowed() {
            authenticateAs(adjuster1User); // Adjuster 1 (id: 101L)

            when(claimRepository.findByClaimNumber("CLM-1001"))
                    .thenReturn(Optional.of(customer1ClaimAssignedToAdjuster1)); // Assigned to 101L

            Claim result = claimAuthorizationService.verifyCanAccessClaim("CLM-1001");
            assertNotNull(result);
            assertEquals(101L, result.getAssignedAdjusterId());
        }

        @Test
        @DisplayName("7. Adjuster accesses another adjuster's claim — denied")
        void adjusterAccessesAnotherAdjusterClaim_Denied() {
            authenticateAs(adjuster1User); // Adjuster 1 (id: 101L)

            when(claimRepository.findByClaimNumber("CLM-2002"))
                    .thenReturn(Optional.of(customer2ClaimAssignedToAdjuster2)); // Assigned to Adjuster 2 (202L)

            assertThrows(AccessDeniedException.class, () ->
                    claimAuthorizationService.verifyCanAccessClaim("CLM-2002")
            );
        }

        @Test
        @DisplayName("8. Adjuster triggers AI assessment on assigned claim — allowed")
        void adjusterTriggersAssessmentOnAssignedClaim_Allowed() {
            authenticateAs(adjuster1User); // Adjuster 1 (id: 101L)

            when(claimRepository.findByClaimNumber("CLM-1001"))
                    .thenReturn(Optional.of(customer1ClaimAssignedToAdjuster1));

            Claim result = claimAuthorizationService.verifyCanManageClaim("CLM-1001");
            assertNotNull(result);
        }

        @Test
        @DisplayName("9. Adjuster triggers AI assessment on unassigned claim — denied")
        void adjusterTriggersAssessmentOnUnassignedClaim_Denied() {
            authenticateAs(adjuster1User);

            when(claimRepository.findByClaimNumber("CLM-1002"))
                    .thenReturn(Optional.of(customer1ClaimUnassigned)); // assignedAdjusterId is null

            assertThrows(AccessDeniedException.class, () ->
                    claimAuthorizationService.verifyCanManageClaim("CLM-1002")
            );
        }

        @Test
        @DisplayName("10. Adjuster updates activity for another adjuster's claim — denied")
        void adjusterUpdatesActivityForAnotherAdjusterClaim_Denied() {
            authenticateAs(adjuster1User);

            when(claimRepository.findByClaimNumber("CLM-2002"))
                    .thenReturn(Optional.of(customer2ClaimAssignedToAdjuster2));

            assertThrows(AccessDeniedException.class, () ->
                    claimAuthorizationService.verifyCanManageClaim("CLM-2002")
            );
        }

        @Test
        @DisplayName("11. Adjuster submits a decision on another adjuster's claim — denied")
        void adjusterSubmitsDecisionOnAnotherAdjusterClaim_Denied() {
            authenticateAs(adjuster1User);

            when(claimRepository.findByClaimNumber("CLM-2002"))
                    .thenReturn(Optional.of(customer2ClaimAssignedToAdjuster2));

            assertThrows(AccessDeniedException.class, () ->
                    claimAuthorizationService.verifyCanManageClaim("CLM-2002")
            );
        }
    }

    @Nested
    @DisplayName("Admin Global Access Tests")
    class AdminAccessTests {

        @Test
        @DisplayName("12. Admin accesses claims across customers — allowed")
        void adminAccessesClaimsAcrossCustomers_Allowed() {
            authenticateAs(adminUser);

            when(claimRepository.findByClaimNumber("CLM-1001"))
                    .thenReturn(Optional.of(customer1ClaimAssignedToAdjuster1));
            when(claimRepository.findByClaimNumber("CLM-2002"))
                    .thenReturn(Optional.of(customer2ClaimAssignedToAdjuster2));
            when(claimRepository.findByClaimNumber("CLM-1002"))
                    .thenReturn(Optional.of(customer1ClaimUnassigned));

            assertNotNull(claimAuthorizationService.verifyCanAccessClaim("CLM-1001"));
            assertNotNull(claimAuthorizationService.verifyCanAccessClaim("CLM-2002"));
            assertNotNull(claimAuthorizationService.verifyCanAccessClaim("CLM-1002"));
        }

        @Test
        @DisplayName("Admin manages unassigned and assigned claims — allowed")
        void adminManagesClaims_Allowed() {
            authenticateAs(adminUser);

            when(claimRepository.findByClaimNumber("CLM-1002"))
                    .thenReturn(Optional.of(customer1ClaimUnassigned));

            Claim result = claimAuthorizationService.verifyCanManageClaim("CLM-1002");
            assertNotNull(result);
        }

        @Test
        @DisplayName("Admin accesses any policy — allowed")
        void adminAccessesAnyPolicy_Allowed() {
            authenticateAs(adminUser);

            when(policyRepository.findByPolicyNumber("POL-1001"))
                    .thenReturn(Optional.of(customer1Policy));

            Policy policy = claimAuthorizationService.verifyCanAccessPolicy("POL-1001");
            assertNotNull(policy);
        }
    }

    @Nested
    @DisplayName("Error & Corner Case Tests")
    class ErrorAndCornerCaseTests {

        @Test
        @DisplayName("Throws ClaimNotFoundException when claim number does not exist")
        void throwsClaimNotFoundExceptionWhenClaimMissing() {
            authenticateAs(adminUser);

            when(claimRepository.findByClaimNumber("CLM-UNKNOWN"))
                    .thenReturn(Optional.empty());

            assertThrows(ClaimNotFoundException.class, () ->
                    claimAuthorizationService.verifyCanAccessClaim("CLM-UNKNOWN")
            );
        }

        @Test
        @DisplayName("Throws PolicyNotFoundException when underlying claim policy is missing")
        void throwsPolicyNotFoundExceptionWhenPolicyMissing() {
            authenticateAs(customer1User);

            when(customerRepository.findByUserId(10L)).thenReturn(Optional.of(customer1));
            when(claimRepository.findByClaimNumber("CLM-1001"))
                    .thenReturn(Optional.of(customer1ClaimAssignedToAdjuster1));
            when(policyRepository.findById(100L))
                    .thenReturn(Optional.empty());

            assertThrows(PolicyNotFoundException.class, () ->
                    claimAuthorizationService.verifyCanAccessClaim("CLM-1001")
            );
        }
    }
}
