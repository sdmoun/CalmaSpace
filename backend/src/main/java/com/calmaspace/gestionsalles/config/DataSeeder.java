package com.calmaspace.gestionsalles.config;

import com.calmaspace.gestionsalles.model.Role;
import com.calmaspace.gestionsalles.model.User;
import com.calmaspace.gestionsalles.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private static final String DEMO_PASSWORD = "Password123!";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        seed("client@calmaspace.com", "Dupont", "Jean", Role.CLIENT);
        seed("suivi@calmaspace.com", "Martin", "Lea", Role.AGENT_SUIVI);
        seed("paiement@calmaspace.com", "Bernard", "Marc", Role.AGENT_PAIEMENT);
        seed("gerant@calmaspace.com", "Sioud", "Amna", Role.GERANT);
    }

    private void seed(String email, String nom, String prenom, Role role) {
        if (userRepository.findByEmail(email).isPresent()) {
            return;
        }
        User user = new User();
        user.setEmail(email);
        user.setNom(nom);
        user.setPrenom(prenom);
        user.setPassword(passwordEncoder.encode(DEMO_PASSWORD));
        user.setRole(role);
        user.setProfilType("Standard");
        userRepository.save(user);
    }
}
