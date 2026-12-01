package com.calmaspace.gestionsalles.controller;

import com.calmaspace.gestionsalles.dto.ProfileResponse;
import com.calmaspace.gestionsalles.dto.UpdateProfileRequest;
import com.calmaspace.gestionsalles.exception.EmailAlreadyUsedException;
import com.calmaspace.gestionsalles.model.User;
import com.calmaspace.gestionsalles.repository.UserRepository;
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

/**
 * Exposes only the authenticated user's own profile (no :id path param),
 * so there is no way to address another client's data (GDS-17 CA4).
 */
@RestController
@RequestMapping("/api/me")
@RequiredArgsConstructor
public class ProfileController {

    private final UserRepository userRepository;

    @GetMapping
    public ResponseEntity<ProfileResponse> getProfile(Authentication authentication) {
        return ResponseEntity.ok(toResponse(currentUser(authentication)));
    }

    @PutMapping
    public ResponseEntity<ProfileResponse> updateProfile(Authentication authentication,
                                                          @Valid @RequestBody UpdateProfileRequest request) {
        User user = currentUser(authentication);

        boolean emailChanged = !user.getEmail().equalsIgnoreCase(request.getEmail().trim());
        if (emailChanged && userRepository.existsByEmailIgnoreCase(request.getEmail().trim())) {
            throw new EmailAlreadyUsedException("Cet email est deja utilise.");
        }

        user.setNom(request.getNom());
        user.setPrenom(request.getPrenom());
        user.setEmail(request.getEmail().trim());
        user.setTelephone(request.getTelephone());
        user.setProfilType(request.getProfilType());
        userRepository.save(user);

        return ResponseEntity.ok(toResponse(user));
    }

    private User currentUser(Authentication authentication) {
        String email = authentication.getName();
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new UsernameNotFoundException("Utilisateur introuvable"));
    }

    private ProfileResponse toResponse(User user) {
        return new ProfileResponse(
                user.getId(), user.getNom(), user.getPrenom(), user.getEmail(),
                user.getTelephone(), user.getProfilType(), user.getRole().name());
    }
}
