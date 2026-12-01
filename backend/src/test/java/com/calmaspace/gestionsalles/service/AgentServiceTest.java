package com.calmaspace.gestionsalles.service;

import com.calmaspace.gestionsalles.dto.CreateAgentRequest;
import com.calmaspace.gestionsalles.exception.EmailAlreadyUsedException;
import com.calmaspace.gestionsalles.model.Role;
import com.calmaspace.gestionsalles.model.User;
import com.calmaspace.gestionsalles.repository.UserRepository;
import com.calmaspace.gestionsalles.security.UserDetailsServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests d'intégration JPA pour {@link AgentService}.
 */
@DataJpaTest
@Import({AgentService.class, UserDetailsServiceImpl.class, AgentServiceTest.TestSecurityConfig.class})
class AgentServiceTest {

    @TestConfiguration
    static class TestSecurityConfig {
        @Bean
        PasswordEncoder passwordEncoder() {
            return new BCryptPasswordEncoder();
        }
    }

    @Autowired
    private AgentService agentService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private UserDetailsServiceImpl userDetailsService;

    @Test
    void creerAgent_creeAgentSuiviEtAgentPaiementAvecMotDePasseEncodeEtConnexionPossible() {
        User suivi = agentService.creerAgent(new CreateAgentRequest(
                "  Martin  ",
                "  Lea ",
                "  Lea.Martin@CalmaSpace.com ",
                "SuiviPass123!",
                Role.AGENT_SUIVI
        ));

        User paiement = agentService.creerAgent(new CreateAgentRequest(
                "Bernard",
                "Marc",
                "marc.bernard@calmaspace.com",
                "PaiementPass123!",
                Role.AGENT_PAIEMENT
        ));

        userRepository.flush();

        assertThat(suivi.getId()).isNotNull();
        assertThat(suivi.getNom()).isEqualTo("Martin");
        assertThat(suivi.getPrenom()).isEqualTo("Lea");
        assertThat(suivi.getEmail()).isEqualTo("lea.martin@calmaspace.com");
        assertThat(suivi.getRole()).isEqualTo(Role.AGENT_SUIVI);
        assertThat(passwordEncoder.matches("SuiviPass123!", suivi.getPassword())).isTrue();

        assertThat(paiement.getRole()).isEqualTo(Role.AGENT_PAIEMENT);
        assertThat(passwordEncoder.matches("PaiementPass123!", paiement.getPassword())).isTrue();

        // CA4 : vérifie que le nouvel agent peut s'authentifier avec ses identifiants
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        Authentication auth = provider.authenticate(
                new UsernamePasswordAuthenticationToken("Lea.Martin@CalmaSpace.com", "SuiviPass123!")
        );
        assertThat(auth.isAuthenticated()).isTrue();
        assertThat(auth.getAuthorities())
                .extracting(Object::toString)
                .contains("ROLE_AGENT_SUIVI");
    }

    @Test
    void creerAgent_emailDejaUtilise_leveEmailAlreadyUsedException() {
        agentService.creerAgent(new CreateAgentRequest(
                "Martin",
                "Lea",
                "lea.martin@calmaspace.com",
                "Password123!",
                Role.AGENT_SUIVI
        ));
        userRepository.flush();

        assertThatThrownBy(() -> agentService.creerAgent(new CreateAgentRequest(
                "Dupont",
                "Paul",
                "  LEA.MARTIN@calmaspace.com ",
                "AutrePass123!",
                Role.AGENT_PAIEMENT
        )))
                .isInstanceOf(EmailAlreadyUsedException.class)
                .hasMessage("Cet email est déjà utilisé.");
    }

    @Test
    void creerAgent_roleNonAgent_leveIllegalArgumentException() {
        assertThatThrownBy(() -> agentService.creerAgent(new CreateAgentRequest(
                "Admin",
                "Test",
                "admin.test@calmaspace.com",
                "Password123!",
                Role.GERANT
        )))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Le rôle doit être AGENT_SUIVI ou AGENT_PAIEMENT");
    }

    @Test
    void listerAgents_retourneUniquementLesAgentsTriesParNomEtPrenom() {
        User client = new User();
        client.setNom("AAA");
        client.setPrenom("Client");
        client.setEmail("client@calmaspace.com");
        client.setPassword("hash");
        client.setRole(Role.CLIENT);
        userRepository.saveAndFlush(client);

        agentService.creerAgent(new CreateAgentRequest(
                "Zola", "Émile", "emile@calmaspace.com", "Password123!", Role.AGENT_PAIEMENT
        ));
        agentService.creerAgent(new CreateAgentRequest(
                "Alpha", "Zoé", "zoe@calmaspace.com", "Password123!", Role.AGENT_SUIVI
        ));

        List<User> agents = agentService.listerAgents();

        assertThat(agents)
                .extracting(User::getEmail)
                .containsExactly("zoe@calmaspace.com", "emile@calmaspace.com");
    }
}
