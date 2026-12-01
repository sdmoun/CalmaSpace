package com.calmaspace.gestionsalles.controller;

import com.calmaspace.gestionsalles.dto.ProfileResponse;
import com.calmaspace.gestionsalles.dto.UpdateProfileRequest;
import com.calmaspace.gestionsalles.exception.EmailAlreadyUsedException;
import com.calmaspace.gestionsalles.model.User;
import com.calmaspace.gestionsalles.repository.UserRepository;
import com.calmaspace.gestionsalles.security.JwtService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Exposes only the authenticated user's own profile (no :id path param),
 * so there is no way to address another client's data (GDS-17 CA4).
 */
@RestController
@RequestMapping("/api/me")
@RequiredArgsConstructor
public class ProfileController {

    private final UserRepository userRepository;
    private final JwtService jwtService;

    @GetMapping
    public ResponseEntity<ProfileResponse> getProfile(Authentication authentication) {
        return ResponseEntity.ok(toResponse(currentUser(authentication), null));
    }

    @PutMapping
    public ResponseEntity<ProfileResponse> updateProfile(Authentication authentication,
                                                          @Valid @RequestBody UpdateProfileRequest request) {
        User user = currentUser(authentication);

        String newEmail = request.getEmail().toLowerCase();
        boolean emailChanged = !user.getEmail().equalsIgnoreCase(newEmail);
        if (emailChanged && userRepository.findByEmail(newEmail).isPresent()) {
            throw new EmailAlreadyUsedException("Cet email est deja utilise.");
        }

        user.setNom(request.getNom());
        user.setPrenom(request.getPrenom());
        user.setEmail(newEmail);
        user.setTelephone(request.getTelephone());
        user.setProfilType(request.getProfilType());
        userRepository.save(user);

        String newToken = emailChanged
                ? jwtService.generateToken(user.getEmail(), Map.of("role", user.getRole().name()))
                : null;

        return ResponseEntity.ok(toResponse(user, newToken));
    }

    private User currentUser(Authentication authentication) {
        String email = authentication.getName();
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("Utilisateur introuvable"));
    }

    private ProfileResponse toResponse(User user, String token) {
        return new ProfileResponse(
                user.getId(), user.getNom(), user.getPrenom(), user.getEmail(),
                user.getTelephone(), user.getProfilType(), user.getRole().name(), token);
    }
}
