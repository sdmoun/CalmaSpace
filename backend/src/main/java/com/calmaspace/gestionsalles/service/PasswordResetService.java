package com.calmaspace.gestionsalles.service;

import com.calmaspace.gestionsalles.dto.ForgotPasswordRequest;
import com.calmaspace.gestionsalles.dto.ResetPasswordRequest;
import com.calmaspace.gestionsalles.model.PasswordResetToken;
import com.calmaspace.gestionsalles.model.User;
import com.calmaspace.gestionsalles.repository.PasswordResetTokenRepository;
import com.calmaspace.gestionsalles.repository.UserRepository;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;

@Service
@RequiredArgsConstructor
public class PasswordResetService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final String MESSAGE = "Si un compte correspond à cette adresse, un lien de réinitialisation lui a été envoyé.";
    private static final String TOKEN_INVALID = "Ce lien de réinitialisation est invalide ou expiré. Demandez-en un nouveau.";

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JavaMailSender mailSender;

    @Value("${app.frontend-url:http://localhost:5173}")
    private String frontendUrl;

    @Value("${spring.mail.username:}")
    private String fromAddress;

    @Transactional
    public String demanderReinitialisation(ForgotPasswordRequest request) {
        userRepository.findByEmailIgnoreCase(request.email().trim()).ifPresent(user -> {
            String token = creerToken();
            PasswordResetToken resetToken = new PasswordResetToken();
            resetToken.setUser(user);
            resetToken.setTokenHash(sha256(token));
            resetToken.setExpiresAt(Instant.now().plus(30, ChronoUnit.MINUTES));
            tokenRepository.save(resetToken);

            try {
                envoyerEmail(user, token);
            } catch (MailException | MessagingException exception) {
                // Le message HTTP reste le même pour une adresse connue ou inconnue.
                // L'erreur est journalisée sans inclure le jeton ni l'adresse demandée.
                org.slf4j.LoggerFactory.getLogger(PasswordResetService.class)
                        .error("Impossible d'envoyer l'email de réinitialisation.", exception);
            }
        });
        return MESSAGE;
    }

    @Transactional
    public void reinitialiser(ResetPasswordRequest request) {
        PasswordResetToken resetToken = tokenRepository.findByTokenHashForUpdate(sha256(request.token()))
                .filter(token -> !token.isUsed() && token.getExpiresAt().isAfter(Instant.now()))
                .orElseThrow(() -> new IllegalArgumentException(TOKEN_INVALID));

        User user = resetToken.getUser();
        user.setPassword(passwordEncoder.encode(request.newPassword()));
        resetToken.setUsed(true);
        userRepository.save(user);
        tokenRepository.save(resetToken);
    }

    private void envoyerEmail(User user, String token) throws MessagingException {
        String lien = frontendUrl.replaceAll("/$", "") + "/reinitialiser-mot-de-passe?token=" + token;
        MimeMessage message = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, StandardCharsets.UTF_8.name());
        helper.setTo(user.getEmail());
        if (fromAddress != null && !fromAddress.isBlank()) helper.setFrom(fromAddress);
        helper.setSubject("Réinitialisation de votre mot de passe CalmaSpace");
        helper.setText("<p>Bonjour " + escapeHtml(user.getPrenom()) + ",</p>"
                + "<p>Pour choisir un nouveau mot de passe, ouvrez ce lien (valable 30 minutes et une seule fois) :</p>"
                + "<p><a href=\"" + lien + "\">Réinitialiser mon mot de passe</a></p>"
                + "<p>Si vous n'avez pas demandé cette réinitialisation, ignorez ce message.</p>", true);
        mailSender.send(message);
    }

    private String creerToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 n'est pas disponible", exception);
        }
    }

    private String escapeHtml(String value) {
        if (value == null) return "";
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
}
