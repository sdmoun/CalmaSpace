package com.calmaspace.gestionsalles.service;

import com.calmaspace.gestionsalles.dto.CreateClientRequest;
import com.calmaspace.gestionsalles.exception.EmailAlreadyUsedException;
import com.calmaspace.gestionsalles.model.Role;
import com.calmaspace.gestionsalles.model.User;
import com.calmaspace.gestionsalles.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class ClientService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public ClientService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public User creerCompte(CreateClientRequest request) {
        String emailNettoye = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(emailNettoye)) {
            throw new EmailAlreadyUsedException("Cet e-mail est déjà utilisé.");
        }

        User client = new User();
        client.setNom(request.nom().trim());
        client.setPrenom(request.prenom().trim());
        client.setEmail(emailNettoye);
        client.setTelephone(request.telephone() == null || request.telephone().isBlank()
                ? null : request.telephone().trim());
        client.setProfilType(request.profilType());
        client.setPassword(passwordEncoder.encode(request.password()));
        client.setRole(Role.CLIENT);

        try {
            return userRepository.saveAndFlush(client);
        } catch (DataIntegrityViolationException ex) {
            // La contrainte unique en base protège aussi deux inscriptions simultanées.
            throw new EmailAlreadyUsedException("Cet e-mail est déjà utilisé.");
        }
    }
}
