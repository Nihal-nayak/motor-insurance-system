package com.motorinsurance.user.service;

import com.motorinsurance.user.dto.AdjusterSummaryDto;
import com.motorinsurance.user.entity.User;
import com.motorinsurance.user.enums.UserRole;
import com.motorinsurance.user.repository.UserRepository;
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
class UserServiceAdjusterTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private UserService userService;

    @Test
    @DisplayName("Should return active adjusters with non-blank full names")
    void testGetActiveAdjusters_Success() {
        User jacob = User.builder()
                .id(2L)
                .email("jacob@motorsure.com")
                .role(UserRole.ADJUSTER)
                .active(true)
                .fullName("Jacob")
                .build();

        User nihal = User.builder()
                .id(3L)
                .email("nihal@motorsure.com")
                .role(UserRole.ADJUSTER)
                .active(true)
                .fullName("Nihal")
                .build();

        when(userRepository.findByRoleAndActiveAndFullNameIsNotNull(UserRole.ADJUSTER, true))
                .thenReturn(List.of(jacob, nihal));

        List<AdjusterSummaryDto> result = userService.getActiveAdjusters();

        assertNotNull(result);
        assertEquals(2, result.size());

        assertEquals(2L, result.get(0).getId());
        assertEquals("Jacob", result.get(0).getFullName());

        assertEquals(3L, result.get(1).getId());
        assertEquals("Nihal", result.get(1).getFullName());

        verify(userRepository).findByRoleAndActiveAndFullNameIsNotNull(UserRole.ADJUSTER, true);
    }

    @Test
    @DisplayName("Should filter out adjusters with empty or whitespace full names")
    void testGetActiveAdjusters_FiltersBlankNames() {
        User validAdjuster = User.builder()
                .id(2L)
                .email("jacob@motorsure.com")
                .role(UserRole.ADJUSTER)
                .active(true)
                .fullName("Jacob")
                .build();

        User blankNameAdjuster = User.builder()
                .id(4L)
                .email("blank@motorsure.com")
                .role(UserRole.ADJUSTER)
                .active(true)
                .fullName("   ")
                .build();

        User emptyNameAdjuster = User.builder()
                .id(5L)
                .email("empty@motorsure.com")
                .role(UserRole.ADJUSTER)
                .active(true)
                .fullName("")
                .build();

        when(userRepository.findByRoleAndActiveAndFullNameIsNotNull(UserRole.ADJUSTER, true))
                .thenReturn(List.of(validAdjuster, blankNameAdjuster, emptyNameAdjuster));

        List<AdjusterSummaryDto> result = userService.getActiveAdjusters();

        assertEquals(1, result.size());
        assertEquals(2L, result.get(0).getId());
        assertEquals("Jacob", result.get(0).getFullName());
    }

    @Test
    @DisplayName("Should return empty list when no adjusters match")
    void testGetActiveAdjusters_Empty() {
        when(userRepository.findByRoleAndActiveAndFullNameIsNotNull(UserRole.ADJUSTER, true))
                .thenReturn(Collections.emptyList());

        List<AdjusterSummaryDto> result = userService.getActiveAdjusters();

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }
}
