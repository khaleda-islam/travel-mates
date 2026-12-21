package com.onetrip.service;

import com.onetrip.dto.RegisterRequest;
import com.onetrip.exception.DuplicateEmailException;
import com.onetrip.model.EmailVerificationToken;
import com.onetrip.model.User;
import com.onetrip.model.UserStatus;
import com.onetrip.repository.EmailVerificationTokenRepository;
import com.onetrip.repository.UserRepository;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AuthServiceTest {

    private final UserRepository userRepository =
            mock(UserRepository.class);

    private final EmailVerificationTokenRepository tokenRepository =
            mock(EmailVerificationTokenRepository.class);

    private final VerificationEmailService verificationEmailService =
            mock(VerificationEmailService.class);

    private final PasswordEncoder passwordEncoder =
            new BCryptPasswordEncoder(12);

    private final AuthService authService =
            new AuthService(
                    userRepository,
                    tokenRepository,
                    passwordEncoder,
                    verificationEmailService
            );

    @BeforeEach
    void setUp() {
        TransactionSynchronizationManager.initSynchronization();
    }

    @AfterEach
    void tearDown() {
        TransactionSynchronizationManager.clearSynchronization();
    }

    @Test
    void login_VerifiedUser_NormalizesEmailAndChecksBcrypt() {
        User user = new User("test@example.com", "Test", passwordEncoder.encode("correct-password"));
        user.setStatus(UserStatus.VERIFIED);
        when(userRepository.findByEmail("test@example.com")).thenReturn(java.util.Optional.of(user));
        assertSame(user, authService.authenticate(new com.onetrip.dto.LoginRequest(
                " TEST@Example.com ", "correct-password", null)));
        verify(userRepository, never()).save(any());
    }

    @Test
    void login_WrongPasswordOrUnknownEmail_ReturnsSameFailure() {
        User user = new User("test@example.com", "Test", passwordEncoder.encode("correct-password"));
        when(userRepository.findByEmail("test@example.com")).thenReturn(java.util.Optional.of(user));
        when(userRepository.findByEmail("unknown@example.com")).thenReturn(java.util.Optional.empty());
        var wrong = assertThrows(org.springframework.security.authentication.BadCredentialsException.class,
                () -> authService.authenticate(new com.onetrip.dto.LoginRequest("test@example.com", "wrong", null)));
        var missing = assertThrows(org.springframework.security.authentication.BadCredentialsException.class,
                () -> authService.authenticate(new com.onetrip.dto.LoginRequest("unknown@example.com", "wrong", null)));
        assertEquals(wrong.getMessage(), missing.getMessage());
    }

    @Test
    void login_UnverifiedUser_IsRejectedAfterPasswordCheck() {
        User user = new User("test@example.com", "Test", passwordEncoder.encode("correct-password"));
        when(userRepository.findByEmail("test@example.com")).thenReturn(java.util.Optional.of(user));
        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> authService.authenticate(new com.onetrip.dto.LoginRequest("test@example.com", "correct-password", null)));
        assertThrows(org.springframework.security.authentication.BadCredentialsException.class,
                () -> authService.authenticate(new com.onetrip.dto.LoginRequest("test@example.com", "wrong", null)));
    }

    @Test
    void register_HashesPasswordAndCreatesUnverifiedUser() {

        RegisterRequest request = new RegisterRequest(
                "TEST@Example.com",
                "SecurePassword123",
                "Test User"
        );

        when(userRepository.existsByEmail("test@example.com"))
                .thenReturn(false);

        when(userRepository.saveAndFlush(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        User user = authService.register(request);

        assertEquals("test@example.com", user.getEmail());
        assertEquals("Test User", user.getDisplayName());
        assertEquals(UserStatus.UNVERIFIED, user.getStatus());

        assertNotEquals("SecurePassword123", user.getPasswordHash());

        assertTrue(passwordEncoder.matches(
                "SecurePassword123",
                user.getPasswordHash()
        ));

        verify(userRepository).saveAndFlush(any(User.class));
        verify(tokenRepository).save(any(EmailVerificationToken.class));
    }

    @Test
    void register_CreatesSecureVerificationToken() {

        RegisterRequest request = new RegisterRequest(
                "test@example.com",
                "SecurePassword123",
                "Test User"
        );

        when(userRepository.existsByEmail("test@example.com"))
                .thenReturn(false);

        when(userRepository.saveAndFlush(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Instant beforeRegistration = Instant.now();

        User user = authService.register(request);

        Instant afterRegistration = Instant.now();

        ArgumentCaptor<EmailVerificationToken> tokenCaptor =
                ArgumentCaptor.forClass(EmailVerificationToken.class);

        verify(tokenRepository).save(tokenCaptor.capture());

        EmailVerificationToken token = tokenCaptor.getValue();

        assertSame(user, token.getUser());

        assertNotNull(token.getTokenHash());
        assertEquals(64, token.getTokenHash().length());
        assertTrue(token.getTokenHash().matches("[0-9a-f]{64}"));

        assertFalse(token.isExpired());
        assertFalse(token.isUsed());

        assertFalse(token.getExpiresAt().isBefore(
                beforeRegistration.plus(24, ChronoUnit.HOURS)
        ));

        assertFalse(token.getExpiresAt().isAfter(
                afterRegistration.plus(24, ChronoUnit.HOURS)
        ));
    }

    @Test
    void register_DuplicateEmail_ThrowsException() {

        RegisterRequest request = new RegisterRequest(
                "TEST@Example.com",
                "SecurePassword123",
                "Test User"
        );

        when(userRepository.existsByEmail("test@example.com"))
                .thenReturn(true);

        assertThrows(
                DuplicateEmailException.class,
                () -> authService.register(request)
        );

        verify(userRepository, never()).saveAndFlush(any(User.class));

        verify(tokenRepository, never())
                .save(any(EmailVerificationToken.class));

        verifyNoInteractions(verificationEmailService);
    }

    @Test
    void register_SendsVerificationEmailAfterCommit() {

        RegisterRequest request = new RegisterRequest(
                "test@example.com",
                "SecurePassword123",
                "Test User"
        );

        when(userRepository.existsByEmail("test@example.com"))
                .thenReturn(false);

        when(userRepository.saveAndFlush(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        authService.register(request);

        // Email must not be sent before the transaction commits.
        verifyNoInteractions(verificationEmailService);

        List<TransactionSynchronization> synchronizations =
                TransactionSynchronizationManager.getSynchronizations();

        assertEquals(1, synchronizations.size());

        // Simulate a successful database commit.
        synchronizations.get(0).afterCommit();

        ArgumentCaptor<String> rawTokenCaptor =
                ArgumentCaptor.forClass(String.class);

        verify(verificationEmailService).sendVerificationEmail(
                eq("test@example.com"),
                rawTokenCaptor.capture()
        );

        String rawToken = rawTokenCaptor.getValue();

        assertNotNull(rawToken);
        assertFalse(rawToken.isBlank());
    }
}
