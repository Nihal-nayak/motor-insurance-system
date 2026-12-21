package com.motorinsurance.admin.controller;

import com.motorinsurance.user.dto.AdjusterSummaryDto;
import com.motorinsurance.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Controller exposing administrative endpoints for MotorSure.
 * All operations require administrative privileges.
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final UserService userService;

    /**
     * Retrieves all active insurance adjusters eligible for claim assignment.
     * Only users with the ADMIN role can access this endpoint.
     *
     * Response contains only id and fullName.
     * Never exposes emails, password hashes, or sensitive profile details.
     *
     * @return list of active adjusters with valid full names (HTTP 200)
     */
    @GetMapping("/adjusters")
    @PreAuthorize("hasRole('ADMIN')")
    public List<AdjusterSummaryDto> getActiveAdjusters() {
        return userService.getActiveAdjusters();
    }
}
