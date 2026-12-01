package com.calmaspace.gestionsalles.service;

import com.calmaspace.gestionsalles.dto.CreateAgentRequest;
import com.calmaspace.gestionsalles.exception.EmailAlreadyUsedException;
import com.calmaspace.gestionsalles.model.Role;
import com.calmaspace.gestionsalles.model.User;
import com.calmaspace.gestionsalles.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

/**
 * Service métier dédié à la gestion des comptes agents par le gérant.
 */
@Service
public class AgentService {

    private static final List<Role> ROLES_AGENTS = List.of(Role.AGENT_SUIVI, Role.AGENT_PAIEMENT);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AgentService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Retourne la liste des comptes agents (suivi et paiement) triés par nom et prénom.
     */
    @Transactional(readOnly = true)
    public List<User> listerAgents() {
        return userRepository.findByRoleInOrderByNomAscPrenomAsc(ROLES_AGENTS);
    }

    /**
     * Crée un compte d'agent de suivi ou d'agent de paiement en vérifiant l'unicité de l'email.
     */
    @Transactional
    public User creerAgent(CreateAgentRequest request) {
        if (request.role() != Role.AGENT_SUIVI && request.role() != Role.AGENT_PAIEMENT) {
            throw new IllegalArgumentException(
                    "Le rôle doit être AGENT_SUIVI ou AGENT_PAIEMENT"
            );
        }

        String emailNettoye = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(emailNettoye)) {
            throw new EmailAlreadyUsedException("Cet email est déjà utilisé.");
        }

        User agent = new User();
        agent.setNom(request.nom().trim());
        agent.setPrenom(request.prenom().trim());
        agent.setEmail(emailNettoye);
        agent.setPassword(passwordEncoder.encode(request.password()));
        agent.setRole(request.role());
        agent.setProfilType("Standard");

        return userRepository.save(agent);
    }
}
