package com.onetrip.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.onetrip.model.User;
import com.onetrip.model.UserStatus;
import com.onetrip.repository.UserRepository;
import com.onetrip.service.VerificationEmailService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class LoginIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder passwords;
    @Autowired org.springframework.security.oauth2.jwt.JwtDecoder decoder;
    @MockBean VerificationEmailService email;

    private User account(boolean verified) {
        User user = new User("login@example.com", "Login Test", passwords.encode("correct-password"));
        if (verified) user.setStatus(UserStatus.VERIFIED);
        return users.saveAndFlush(user);
    }

    private org.springframework.test.web.servlet.ResultActions login(String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsBytes(Map.of("email", " LOGIN@Example.com ",
                        "password", password, "inviteToken", "pending-invite"))));
    }

    @Test
    void login_ReturnsMatchingExpirationAndTokenAccessAcrossRequests() throws Exception {
        User user = account(true);
        var result = login("correct-password").andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresInSeconds").value(86400))
                .andExpect(jsonPath("$.user.id").value(user.getId().toString()))
                .andExpect(jsonPath("$.user.verified").value(true))
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.pendingInviteToken").value("pending-invite"))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().string("X-Token-Expires-In", "86400"))
                .andReturn();
        var body = mapper.readTree(result.getResponse().getContentAsString());
        String token = body.get("accessToken").asText();
        var jwt = decoder.decode(token);
        assertEquals(jwt.getExpiresAt().toString(), body.get("expiresAt").asText());
        assertEquals(body.get("expiresAt").asText(), result.getResponse().getHeader("X-Token-Expires-At"));
        assertNull(result.getRequest().getSession(false));
        for (int i = 0; i < 2; i++) {
            mvc.perform(get("/api/v1/trips").header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.content").isArray());
        }
        mvc.perform(get("/api/v1/trips")).andExpect(status().isUnauthorized());
        // Verify @AuthenticationPrincipal UUID reaches the existing trip service.
        mvc.perform(post("/api/v1/trips").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Login trip\",\"destination\":\"Toronto\",\"startDate\":\"2026-11-01\",\"endDate\":\"2026-11-03\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void invalidCredentialsAndUnverifiedAccount_IssueNoToken() throws Exception {
        account(false);
        login("wrong").andExpect(status().isUnauthorized()).andExpect(jsonPath("$.accessToken").doesNotExist())
                .andExpect(jsonPath("$.message").isNotEmpty());
        login("correct-password").andExpect(status().isForbidden()).andExpect(jsonPath("$.accessToken").doesNotExist());
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void expiredMalformedAndWronglySignedTokens_AreUnauthorized() throws Exception {
        User user = account(true);
        String secret = "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=";
        var expiredService = new JwtService(secret, 1,
                Clock.fixed(Instant.now().minusSeconds(10), ZoneOffset.UTC));
        var wrongService = new JwtService("AQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQE=", 86400);
        for (String token : new String[]{expiredService.issue(user.getId()).getTokenValue(),
                wrongService.issue(user.getId()).getTokenValue(), "malformed"}) {
            mvc.perform(get("/api/v1/trips").header("Authorization", "Bearer " + token))
                    .andExpect(status().isUnauthorized()).andExpect(header().exists("WWW-Authenticate"));
        }
    }

    @Test
    void cors_ExposesExpirationHeadersToFrontend() throws Exception {
        account(true);
        mvc.perform(post("/api/v1/auth/login").header("Origin", "http://localhost:3000")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"login@example.com\",\"password\":\"correct-password\"}"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Expose-Headers", "X-Token-Expires-At, X-Token-Expires-In"));
    }
}
