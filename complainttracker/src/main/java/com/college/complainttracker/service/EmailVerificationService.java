package com.college.complainttracker.service;

import com.college.complainttracker.model.EmailVerificationToken;
import com.college.complainttracker.model.User;
import com.college.complainttracker.repository.EmailVerificationTokenRepository;
import com.college.complainttracker.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

@Service
public class EmailVerificationService {

    private static final SecureRandom RANDOM = new SecureRandom();

    @Autowired
    private EmailVerificationTokenRepository tokenRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JavaMailSender mailSender;

    @Value("${app.base-url}")
    private String baseUrl;

    @Value("${app.mail.from}")
    private String fromAddress;

    @Transactional
    public void sendVerificationEmail(User user) {
        tokenRepository.deleteForUserId(user.getId());

        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        EmailVerificationToken token = new EmailVerificationToken(
                user,
                sha256(rawToken),
                Instant.now().plus(30, ChronoUnit.MINUTES)
        );
        tokenRepository.save(token);

        String url = baseUrl.replaceAll("/+$", "")
                + "/verify-email?token=" + rawToken;

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(user.getEmail());
        message.setSubject("Verify your Complaint Tracker email");
        message.setText(
                "Hello " + user.getFullName() + ",\n\n"
                + "Please verify your email address using this link:\n"
                + url + "\n\n"
                + "This link expires in 30 minutes. If you did not create this account, "
                + "you can ignore this email."
        );

        mailSender.send(message);
    }

    @Transactional
    public boolean verifyEmail(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return false;
        }

        Optional<EmailVerificationToken> result =
                tokenRepository.findByTokenHash(sha256(rawToken));

        if (result.isEmpty()) {
            return false;
        }

        EmailVerificationToken token = result.get();

        if (!token.getExpiresAt().isAfter(Instant.now())) {
            tokenRepository.delete(token);
            return false;
        }

        User user = token.getUser();
        user.setEmailVerified(true);
        userRepository.save(user);
        tokenRepository.deleteForUserId(user.getId());

        return true;
    }

    private String sha256(String value) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable.", e);
        }
    }
}