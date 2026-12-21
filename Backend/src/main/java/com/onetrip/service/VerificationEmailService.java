package com.onetrip.service;

import com.onetrip.exception.VerificationEmailException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class VerificationEmailService {

    private final JavaMailSender mailSender;
    private final String senderAddress;
    private final String frontendUrl;

    public VerificationEmailService(
            JavaMailSender mailSender,
            @Value("${app.mail.from}") String senderAddress,
            @Value("${app.frontend-url}") String frontendUrl) {

        this.mailSender = mailSender;
        this.senderAddress = senderAddress;
        this.frontendUrl = frontendUrl;
    }

    public void sendVerificationEmail(String email, String token) {

        String verificationLink = frontendUrl
                + "/verify-email?token="
                + token;

        SimpleMailMessage message = new SimpleMailMessage();

        message.setFrom(senderAddress);
        message.setTo(email);
        message.setSubject("Verify your Travel Mates account");

        message.setText(
                "Welcome to Travel Mates!\n\n"
                + "Please verify your email address by visiting:\n"
                + verificationLink
                + "\n\nIf you did not create this account, "
                + "you can ignore this email."
        );

        try {
            mailSender.send(message);
        } catch (MailException ex) {
            throw new VerificationEmailException(ex);
        }
    }
}
