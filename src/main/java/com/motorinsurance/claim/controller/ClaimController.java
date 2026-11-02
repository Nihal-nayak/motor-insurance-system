
package com.motorinsurance.claim.controller;

import com.motorinsurance.claim.dto.ClaimRegistrationResponseDto;
import com.motorinsurance.claim.dto.ClaimResponseDto;
import com.motorinsurance.claim.dto.CreateClaimRequestDto;
import com.motorinsurance.claim.service.ClaimService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/claims")
@RequiredArgsConstructor
public class ClaimController {

    private final ClaimService claimService;

    // Retrieve an existing claim using its claim number.
    @GetMapping("/{claimNumber}")
    public ResponseEntity<ClaimResponseDto> getClaimByNumber(
            @PathVariable String claimNumber) {

        return ResponseEntity.ok(
                claimService.getClaimByNumber(claimNumber)
        );
    }

    // Register a new First Notice of Loss (FNOL).
    @PostMapping
    public ResponseEntity<ClaimRegistrationResponseDto> registerClaim(
            @Valid @RequestBody CreateClaimRequestDto request) {

        ClaimRegistrationResponseDto response =
                claimService.registerClaim(request);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
