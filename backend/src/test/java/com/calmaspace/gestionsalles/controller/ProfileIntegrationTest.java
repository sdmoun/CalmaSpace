package com.calmaspace.gestionsalles.controller;

import com.calmaspace.gestionsalles.model.Role;
import com.calmaspace.gestionsalles.model.User;
import com.calmaspace.gestionsalles.repository.UserRepository;
import com.calmaspace.gestionsalles.security.JwtService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests d'integration US1.2 (CA3 et CA4) : contexte Spring complet, base H2 reelle,
 * aucun mock sur UserRepository/PasswordEncoder/JwtService.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ProfileIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @PersistenceContext
    private EntityManager entityManager;

    private User userA;
    private User userB;

    @BeforeEach
    void setUp() {
        userA = creerUtilisateur("userA.integration@test.com", "Alpha", "Anna");
        userB = creerUtilisateur("userB.integration@test.com", "Beta", "Bruno");
    }

    private User creerUtilisateur(String email, String nom, String prenom) {
        User user = new User();
        user.setEmail(email);
        user.setNom(nom);
        user.setPrenom(prenom);
        user.setTelephone("0600000000");
        user.setProfilType("Standard");
        user.setPassword(passwordEncoder.encode("Password123!"));
        user.setRole(Role.CLIENT);
        return userRepository.save(user);
    }

    private String tokenPour(User user) {
        return jwtService.generateToken(user.getEmail(), Map.of("role", user.getRole().name()));
    }

    @Test
    void putPuisGet_modificationEstBienRelueEnBase() throws Exception {
        String token = tokenPour(userA);

        String body = """
                {"nom":"Alpha","prenom":"Anna-Modifiee","email":"userA.integration@test.com","telephone":"0611111111","profilType":"Premium"}
                """;

        mockMvc.perform(put("/api/me")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.prenom").value("Anna-Modifiee"));

        // Force l'ecriture physique en base et vide le cache de 1er niveau Hibernate,
        // pour que le GET qui suit reparte d'une vraie lecture SQL (pas de l'entite en memoire).
        entityManager.flush();
        entityManager.clear();

        // CA3 : une consultation separee (nouvel appel GET) doit relire la donnee persistee,
        // pas seulement la reponse renvoyee par le PUT.
        mockMvc.perform(get("/api/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.prenom").value("Anna-Modifiee"))
                .andExpect(jsonPath("$.telephone").value("0611111111"))
                .andExpect(jsonPath("$.profilType").value("Premium"));

        User relu = userRepository.findById(userA.getId()).orElseThrow();
        assertThat(relu.getPrenom()).isEqualTo("Anna-Modifiee");
        assertThat(relu.getTelephone()).isEqualTo("0611111111");
    }

    @Test
    void getProfile_renvoieToujoursSesPropresDonnees_jamaisCellesDUnAutre() throws Exception {
        String tokenA = tokenPour(userA);

        mockMvc.perform(get("/api/me")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("userA.integration@test.com"))
                .andExpect(jsonPath("$.nom").value("Alpha"))
                .andExpect(jsonPath("$.email").value(org.hamcrest.Matchers.not("userB.integration@test.com")));
    }

    @Test
    void updateProfile_avecEmailDeB_retourne409EtNeModifiePasB() throws Exception {
        String tokenA = tokenPour(userA);

        String body = """
                {"nom":"Alpha","prenom":"Anna","email":"userB.integration@test.com","telephone":"0600000000","profilType":"Standard"}
                """;

        mockMvc.perform(put("/api/me")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").exists());

        entityManager.flush();
        entityManager.clear();

        // B ne doit pas avoir ete touche par la tentative de A.
        User bRelu = userRepository.findById(userB.getId()).orElseThrow();
        assertThat(bRelu.getNom()).isEqualTo("Beta");
        assertThat(bRelu.getPrenom()).isEqualTo("Bruno");
        assertThat(bRelu.getEmail()).isEqualTo("userB.integration@test.com");

        // A non plus n'a pas ete modifie puisque la mise a jour a echoue.
        User aRelu = userRepository.findById(userA.getId()).orElseThrow();
        assertThat(aRelu.getEmail()).isEqualTo("userA.integration@test.com");
    }
}
