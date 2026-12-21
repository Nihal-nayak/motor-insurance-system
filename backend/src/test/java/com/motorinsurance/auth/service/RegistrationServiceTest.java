package com.motorinsurance.auth.service;

import com.motorinsurance.auth.dto.RegistrationRequestDto;
import com.motorinsurance.auth.dto.RegistrationResponseDto;
import com.motorinsurance.auth.exception.DuplicateEmailException;
import com.motorinsurance.customer.entity.Customer;
import com.motorinsurance.customer.repository.CustomerRepository;
import com.motorinsurance.user.entity.User;
import com.motorinsurance.user.enums.UserRole;
import com.motorinsurance.user.repository.UserRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for the user registration flow in AuthenticationService.
 */
@ExtendWith(MockitoExtension.class)
class RegistrationServiceTest {

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private com.motorinsurance.security.jwt.JwtService jwtService;

    @Mock
    private com.motorinsurance.security.jwt.JwtProperties jwtProperties;

    @Spy
    private PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @InjectMocks
    private AuthenticationService authenticationService;

    private RegistrationRequestDto buildValidRequest() {
        return RegistrationRequestDto.builder()
                .email("demo@motorinsurance.com")
                .password("Demo@12345")
                .fullName("Demo Customer")
                .phone("9876543210")
                .build();
    }

    @Test
    void shouldRegisterNewUserSuccessfully() {
        RegistrationRequestDto request = buildValidRequest();

        when(userRepository.existsByEmail("demo@motorinsurance.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(100L);
            return user;
        });
        when(customerRepository.save(any(Customer.class))).thenAnswer(invocation -> {
            Customer customer = invocation.getArgument(0);
            customer.setId(200L);
            return customer;
        });

        RegistrationResponseDto response = authenticationService.register(request);

        assertNotNull(response);
        assertEquals(100L, response.getUserId());
        assertEquals("demo@motorinsurance.com", response.getEmail());
        assertEquals(UserRole.POLICYHOLDER, response.getRole());
        assertEquals("Registration successful", response.getMessage());
    }

    @Test
    void shouldEncodePasswordBeforeSaving() {
        RegistrationRequestDto request = buildValidRequest();

        when(userRepository.existsByEmail("demo@motorinsurance.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(100L);
            return user;
        });
        when(customerRepository.save(any(Customer.class))).thenAnswer(invocation -> {
            Customer customer = invocation.getArgument(0);
            customer.setId(200L);
            return customer;
        });

        authenticationService.register(request);

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());

        User savedUser = userCaptor.getValue();
        // Password must be a BCrypt hash, not the raw password
        assertTrue(savedUser.getPasswordHash().startsWith("$2a$") || savedUser.getPasswordHash().startsWith("$2b$"),
                "Password must be BCrypt encoded");
        assertTrue(passwordEncoder.matches("Demo@12345", savedUser.getPasswordHash()),
                "Encoded password must match the original raw password");
    }

    @Test
    void shouldAlwaysAssignPolicyholderRole() {
        RegistrationRequestDto request = buildValidRequest();

        when(userRepository.existsByEmail("demo@motorinsurance.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(100L);
            return user;
        });
        when(customerRepository.save(any(Customer.class))).thenAnswer(invocation -> {
            Customer customer = invocation.getArgument(0);
            customer.setId(200L);
            return customer;
        });

        authenticationService.register(request);

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());

        assertEquals(UserRole.POLICYHOLDER, userCaptor.getValue().getRole());
        assertTrue(userCaptor.getValue().getActive());
    }

    @Test
    void shouldCreateCustomerProfileLinkedToUser() {
        RegistrationRequestDto request = buildValidRequest();

        when(userRepository.existsByEmail("demo@motorinsurance.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(100L);
            return user;
        });
        when(customerRepository.save(any(Customer.class))).thenAnswer(invocation -> {
            Customer customer = invocation.getArgument(0);
            customer.setId(200L);
            return customer;
        });

        authenticationService.register(request);

        ArgumentCaptor<Customer> customerCaptor = ArgumentCaptor.forClass(Customer.class);
        verify(customerRepository).save(customerCaptor.capture());

        Customer savedCustomer = customerCaptor.getValue();
        assertEquals(100L, savedCustomer.getUserId());
        assertEquals("Demo Customer", savedCustomer.getFullName());
        assertEquals("9876543210", savedCustomer.getPhone());
    }

    @Test
    void shouldThrowDuplicateEmailExceptionWhenEmailExists() {
        RegistrationRequestDto request = buildValidRequest();

        when(userRepository.existsByEmail("demo@motorinsurance.com")).thenReturn(true);

        DuplicateEmailException ex = assertThrows(
                DuplicateEmailException.class,
                () -> authenticationService.register(request)
        );

        assertTrue(ex.getMessage().contains("demo@motorinsurance.com"));
        verify(userRepository, never()).save(any(User.class));
        verify(customerRepository, never()).save(any(Customer.class));
    }

    @Test
    void shouldTrimAndLowercaseEmail() {
        RegistrationRequestDto request = RegistrationRequestDto.builder()
                .email("  Demo@MotorInsurance.COM  ")
                .password("Demo@12345")
                .fullName("Demo Customer")
                .phone("9876543210")
                .build();

        when(userRepository.existsByEmail("demo@motorinsurance.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(100L);
            return user;
        });
        when(customerRepository.save(any(Customer.class))).thenAnswer(invocation -> {
            Customer customer = invocation.getArgument(0);
            customer.setId(200L);
            return customer;
        });

        RegistrationResponseDto response = authenticationService.register(request);

        assertEquals("demo@motorinsurance.com", response.getEmail());
    }

    @Test
    void shouldNotExposePasswordHashInResponse() {
        RegistrationRequestDto request = buildValidRequest();

        when(userRepository.existsByEmail("demo@motorinsurance.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(100L);
            return user;
        });
        when(customerRepository.save(any(Customer.class))).thenAnswer(invocation -> {
            Customer customer = invocation.getArgument(0);
            customer.setId(200L);
            return customer;
        });

        RegistrationResponseDto response = authenticationService.register(request);

        // RegistrationResponseDto only has userId, email, role, message — no password field
        assertNotNull(response.getUserId());
        assertNotNull(response.getEmail());
        assertNotNull(response.getRole());
        assertNotNull(response.getMessage());
    }
}
