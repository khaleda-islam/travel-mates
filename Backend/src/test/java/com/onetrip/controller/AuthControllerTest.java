package com.onetrip.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.onetrip.dto.RegisterRequest;
import com.onetrip.exception.DuplicateEmailException;
import com.onetrip.model.User;
import com.onetrip.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@AutoConfigureMockMvc(addFilters = false)
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private AuthService authService;

    @MockBean
    private com.onetrip.config.JwtService jwtService;

    @Test
    void register_ValidRequest_Returns201() throws Exception {

        RegisterRequest request = new RegisterRequest(
                "test@example.com",
                "SecurePassword123",
                "Test User"
        );

        User user = new User(
                "test@example.com",
                "Test User",
                "hashed-password"
        );

        UUID userId = UUID.randomUUID();
        user.setId(userId);

        when(authService.register(any(RegisterRequest.class)))
                .thenReturn(user);

        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(userId.toString()))
                .andExpect(jsonPath("$.status").value("UNVERIFIED"));
    }

    @Test
    void register_InvalidEmail_Returns400() throws Exception {

        RegisterRequest request = new RegisterRequest(
                "invalid-email",
                "SecurePassword123",
                "Test User"
        );

        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void register_ShortPassword_Returns400() throws Exception {

        RegisterRequest request = new RegisterRequest(
                "test@example.com",
                "123",
                "Test User"
        );

        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void register_DuplicateEmail_Returns409() throws Exception {

        RegisterRequest request = new RegisterRequest(
                "test@example.com",
                "SecurePassword123",
                "Test User"
        );

        when(authService.register(any(RegisterRequest.class)))
                .thenThrow(new DuplicateEmailException());

        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"));
    }
}
