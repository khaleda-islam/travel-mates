package com.onetrip.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.onetrip.model.*;
import com.onetrip.repository.*;
import com.onetrip.service.VerificationEmailService;
import com.onetrip.util.VerificationTokenUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import org.mockito.ArgumentCaptor;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class EmailVerificationIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired UserRepository users;
    @Autowired EmailVerificationTokenRepository tokens;
    @Autowired PasswordEncoder passwords;
    @MockBean VerificationEmailService email;

    @Test
    void registerThenVerifyThenLogin_AllowsProtectedAccessAndRejectsReuse() throws Exception {
        String address = "verify-" + java.util.UUID.randomUUID() + "@example.com";
        String credentials = mapper.writeValueAsString(Map.of("email", address, "password", "correct-password"));
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("email", address, "password", "correct-password", "displayName", "Verification Test"))))
                .andExpect(status().isCreated());
        ArgumentCaptor<String> deliveredToken = ArgumentCaptor.forClass(String.class);
        verify(email).sendVerificationEmail(eq(address), deliveredToken.capture());
        String raw = deliveredToken.getValue();
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(credentials))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/auth/verify").param("token", raw))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.accessToken").doesNotExist());
        assertEquals(UserStatus.VERIFIED, users.findByEmail(address).orElseThrow().getStatus());
        mvc.perform(get("/api/v1/auth/verify").param("token", raw))
                .andExpect(status().isBadRequest());
        var login = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(credentials))
                .andExpect(status().isOk()).andReturn();
        String bearer = mapper.readTree(login.getResponse().getContentAsString()).get("accessToken").asText();
        mvc.perform(get("/api/v1/trips").header("Authorization", "Bearer " + bearer)).andExpect(status().isOk());
    }

    @Test
    void simultaneousConfirmation_ConsumesTokenOnlyOnce() throws Exception {
        User user = users.saveAndFlush(new User("race-" + java.util.UUID.randomUUID() + "@example.com",
                "Test", passwords.encode("correct-password")));
        String raw = VerificationTokenUtil.generateToken();
        tokens.saveAndFlush(new EmailVerificationToken(user, VerificationTokenUtil.hashToken(raw), Instant.now().plusSeconds(300)));
        var executor = java.util.concurrent.Executors.newFixedThreadPool(2);
        var start = new java.util.concurrent.CountDownLatch(1);
        try {
            java.util.concurrent.Callable<Integer> confirm = () -> {
                start.await();
                return mvc.perform(get("/api/v1/auth/verify").param("token", raw))
                        .andReturn().getResponse().getStatus();
            };
            var first = executor.submit(confirm);
            var second = executor.submit(confirm);
            start.countDown();
            var statuses = java.util.stream.Stream.of(first.get(10, java.util.concurrent.TimeUnit.SECONDS),
                    second.get(10, java.util.concurrent.TimeUnit.SECONDS)).sorted().toList();
            assertEquals(java.util.List.of(200, 400), statuses);
            assertEquals(UserStatus.VERIFIED, users.findById(user.getId()).orElseThrow().getStatus());
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void missingMalformedAndUnknownTokens_AreBadRequests() throws Exception {
        mvc.perform(get("/api/v1/auth/verify")).andExpect(status().isBadRequest());
        for (String raw : new String[]{"", "malformed", VerificationTokenUtil.generateToken()}) {
            mvc.perform(get("/api/v1/auth/verify").param("token", raw))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));
        }
    }

    @Test
    @Transactional
    void expiredAndPreviouslyUsedTokens_DoNotVerifyUser() throws Exception {
        User user = users.saveAndFlush(new User("expired@example.com", "Test", passwords.encode("correct-password")));
        String expiredRaw = VerificationTokenUtil.generateToken();
        EmailVerificationToken expired = tokens.saveAndFlush(new EmailVerificationToken(user,
                VerificationTokenUtil.hashToken(expiredRaw), Instant.now().minusSeconds(1)));
        mvc.perform(get("/api/v1/auth/verify").param("token", expiredRaw)).andExpect(status().isBadRequest());
        assertEquals(UserStatus.UNVERIFIED, user.getStatus());
        assertFalse(expired.isUsed());
        String usedRaw = VerificationTokenUtil.generateToken();
        EmailVerificationToken used = new EmailVerificationToken(user, VerificationTokenUtil.hashToken(usedRaw), Instant.now().plusSeconds(100));
        used.markUsed();
        tokens.saveAndFlush(used);
        mvc.perform(get("/api/v1/auth/verify").param("token", usedRaw)).andExpect(status().isBadRequest());
        assertEquals(UserStatus.UNVERIFIED, user.getStatus());
    }
}
