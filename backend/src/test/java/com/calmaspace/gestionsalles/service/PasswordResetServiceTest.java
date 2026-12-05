package com.calmaspace.gestionsalles.service;

import com.calmaspace.gestionsalles.dto.ForgotPasswordRequest;
import com.calmaspace.gestionsalles.dto.ResetPasswordRequest;
import com.calmaspace.gestionsalles.model.PasswordResetToken;
import com.calmaspace.gestionsalles.model.User;
import com.calmaspace.gestionsalles.repository.PasswordResetTokenRepository;
import com.calmaspace.gestionsalles.repository.UserRepository;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PasswordResetServiceTest {

    private UserRepository userRepository;
    private PasswordResetTokenRepository tokenRepository;
    private PasswordEncoder passwordEncoder;
    private JavaMailSender mailSender;
    private PasswordResetService service;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        tokenRepository = mock(PasswordResetTokenRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        mailSender = mock(JavaMailSender.class);
        when(mailSender.createMimeMessage()).thenReturn(mock(MimeMessage.class));
        service = new PasswordResetService(userRepository, tokenRepository, passwordEncoder, mailSender);
    }

    @Test
    void demandeRetourneLeMemeMessagePourEmailConnuOuInconnu() {
        User user = new User();
        user.setEmail("eya@example.com");
        user.setPrenom("Eya");
        when(userRepository.findByEmailIgnoreCase("eya@example.com")).thenReturn(Optional.of(user));

        String connu = service.demanderReinitialisation(new ForgotPasswordRequest("eya@example.com"));
        String inconnu = service.demanderReinitialisation(new ForgotPasswordRequest("absent@example.com"));

        assertThat(connu).isEqualTo(inconnu);
        verify(mailSender).send(any(MimeMessage.class));
        verify(tokenRepository).save(argThat(token -> token.getTokenHash().length() == 64
                && !token.getTokenHash().equals("eya@example.com")
                && token.getExpiresAt().isAfter(Instant.now())));
    }

    @Test
    void reinitialisationMetAJourLeHashEtConsommeLeJeton() {
        PasswordResetToken token = new PasswordResetToken();
        token.setUser(new User());
        token.setExpiresAt(Instant.now().plusSeconds(300));
        token.setUsed(false);
        when(tokenRepository.findByTokenHashForUpdate(any())).thenReturn(Optional.of(token));
        when(passwordEncoder.encode("motdepasseNouveau123")).thenReturn("hash-securise");

        service.reinitialiser(new ResetPasswordRequest("secret-token", "motdepasseNouveau123"));

        assertThat(token.getUser().getPassword()).isEqualTo("hash-securise");
        assertThat(token.isUsed()).isTrue();
        verify(userRepository).save(token.getUser());
        verify(tokenRepository).save(token);
    }

    @Test
    void reinitialisationRefuseJetonExpireOuDejaUtilise() {
        PasswordResetToken token = new PasswordResetToken();
        token.setExpiresAt(Instant.now().minusSeconds(1));
        token.setUsed(false);
        when(tokenRepository.findByTokenHashForUpdate(any())).thenReturn(Optional.of(token));

        assertThatThrownBy(() -> service.reinitialiser(new ResetPasswordRequest("secret", "motdepasseNouveau123")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("invalide ou expiré");

        token.setExpiresAt(Instant.now().plusSeconds(60));
        token.setUsed(true);
        assertThatThrownBy(() -> service.reinitialiser(new ResetPasswordRequest("secret", "motdepasseNouveau123")))
                .isInstanceOf(IllegalArgumentException.class);
        verify(userRepository, never()).save(any());
    }
}
