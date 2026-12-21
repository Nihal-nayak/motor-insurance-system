package com.motorinsurance.admin.controller;

import com.motorinsurance.user.dto.AdjusterSummaryDto;
import com.motorinsurance.user.service.UserService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminControllerTest {

    @Mock
    private UserService userService;

    @InjectMocks
    private AdminController adminController;

    @Test
    @DisplayName("Should return list of active adjusters with id and fullName")
    void testGetActiveAdjusters_Success() {
        List<AdjusterSummaryDto> adjusters = List.of(
                AdjusterSummaryDto.builder().id(2L).fullName("Jacob").build(),
                AdjusterSummaryDto.builder().id(3L).fullName("Nihal").build()
        );

        when(userService.getActiveAdjusters()).thenReturn(adjusters);

        List<AdjusterSummaryDto> response = adminController.getActiveAdjusters();

        assertNotNull(response);
        assertEquals(2, response.size());
        assertEquals(2L, response.get(0).getId());
        assertEquals("Jacob", response.get(0).getFullName());
        assertEquals(3L, response.get(1).getId());
        assertEquals("Nihal", response.get(1).getFullName());

        verify(userService).getActiveAdjusters();
    }

    @Test
    @DisplayName("Should return empty list when no active adjusters found")
    void testGetActiveAdjusters_Empty() {
        when(userService.getActiveAdjusters()).thenReturn(Collections.emptyList());

        List<AdjusterSummaryDto> response = adminController.getActiveAdjusters();

        assertNotNull(response);
        assertTrue(response.isEmpty());

        verify(userService).getActiveAdjusters();
    }
}
