package com.calmaspace.gestionsalles.controller;

import com.calmaspace.gestionsalles.dto.LoginRequest;
import com.calmaspace.gestionsalles.dto.LoginResponse;
import com.calmaspace.gestionsalles.dto.ClientRegistrationResponse;
import com.calmaspace.gestionsalles.dto.CreateClientRequest;
import com.calmaspace.gestionsalles.dto.ForgotPasswordRequest;
import com.calmaspace.gestionsalles.dto.ResetPasswordRequest;
import com.calmaspace.gestionsalles.model.User;
import com.calmaspace.gestionsalles.repository.UserRepository;
import com.calmaspace.gestionsalles.security.JwtService;
import com.calmaspace.gestionsalles.service.ClientService;
import com.calmaspace.gestionsalles.service.PasswordResetService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final UserRepository userRepository;
    private final JwtService jwtService;
    private final ClientService clientService;
    private final PasswordResetService passwordResetService;

    @PostMapping("/register")
    public ResponseEntity<ClientRegistrationResponse> register(@Valid @RequestBody CreateClientRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ClientRegistrationResponse.from(clientService.creerCompte(request)));
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<Map<String, String>> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        return ResponseEntity.ok(Map.of("message", passwordResetService.demanderReinitialisation(request)));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<Map<String, String>> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        passwordResetService.reinitialiser(request);
        return ResponseEntity.ok(Map.of("message", "Votre mot de passe a été réinitialisé. Vous pouvez vous connecter."));
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        String emailNettoye = request.getEmail().trim();
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(emailNettoye, request.getPassword()));

        User user = userRepository.findByEmailIgnoreCase(emailNettoye)
                .orElseThrow(() -> new UsernameNotFoundException("Utilisateur introuvable"));

        String token = jwtService.generateToken(user.getEmail(), Map.of("role", user.getRole().name()));

        return ResponseEntity.ok(new LoginResponse(
                token, user.getRole().name(), user.getNom(), user.getPrenom(), user.getEmail()));
    }
}
