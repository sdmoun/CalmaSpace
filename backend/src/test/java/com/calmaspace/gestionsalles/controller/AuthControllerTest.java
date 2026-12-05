package com.calmaspace.gestionsalles.controller;

import com.calmaspace.gestionsalles.config.SecurityConfig;
import com.calmaspace.gestionsalles.model.Role;
import com.calmaspace.gestionsalles.model.User;
import com.calmaspace.gestionsalles.repository.UserRepository;
import com.calmaspace.gestionsalles.security.JwtAuthFilter;
import com.calmaspace.gestionsalles.security.JwtService;
import com.calmaspace.gestionsalles.security.RestAccessDeniedHandler;
import com.calmaspace.gestionsalles.security.RestAuthenticationEntryPoint;
import com.calmaspace.gestionsalles.security.UserDetailsServiceImpl;
import com.calmaspace.gestionsalles.service.AgentService;
import com.calmaspace.gestionsalles.service.ClientService;
import com.calmaspace.gestionsalles.service.PasswordResetService;
import com.calmaspace.gestionsalles.service.PaiementService;
import com.calmaspace.gestionsalles.service.ReservationService;
import com.calmaspace.gestionsalles.service.TarifService;
import com.calmaspace.gestionsalles.service.SalleService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests d'authentification et de protection des routes pour {@link AuthController} (US2.1).
 */
@WebMvcTest({
        AuthController.class,
        ProfileController.class,
        SalleController.class,
        SuiviController.class,
        PaiementController.class,
        AgentController.class
})
@Import({
        SecurityConfig.class,
        JwtAuthFilter.class,
        JwtService.class,
        UserDetailsServiceImpl.class,
        RestAccessDeniedHandler.class,
        RestAuthenticationEntryPoint.class
})
@TestPropertySource(properties = {
        "app.jwt.secret=calmaspace-test-secret-key-min-32-bytes-long!!",
        "app.jwt.expiration-ms=3600000"
})
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private SalleService salleService;

    @MockitoBean
    private AgentService agentService;

    @MockitoBean
    private ClientService clientService;

    @MockitoBean
    private PasswordResetService passwordResetService;

    @MockitoBean
    private TarifService tarifService;

    @MockitoBean
    private ReservationService reservationService;

    @MockitoBean
    private PaiementService paiementService;

    @Test
    void register_creeClientSansRenvoyerMotDePasse() throws Exception {
        User client = new User();
        client.setId(9L);
        client.setNom("Dupont");
        client.setPrenom("Eya");
        client.setEmail("eya@example.com");
        client.setProfilType("ETUDIANT");
        client.setRole(Role.CLIENT);
        when(clientService.creerCompte(org.mockito.ArgumentMatchers.any()))
                .thenReturn(client);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nom":"Dupont","prenom":"Eya","email":"eya@example.com",
                                 "password":"secret123","profilType":"ETUDIANT","role":"GERANT"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("CLIENT"))
                .andExpect(jsonPath("$.email").value("eya@example.com"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void register_donneesInvalides_retourne400() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nom":"","prenom":"Eya","email":"pas-un-email",
                                 "password":"123","profilType":"INCONNU"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields").exists());
    }

    @Test
    void forgotPassword_retourneUnMessageGenerique() throws Exception {
        when(passwordResetService.demanderReinitialisation(org.mockito.ArgumentMatchers.any()))
                .thenReturn("Si un compte correspond à cette adresse, un lien de réinitialisation lui a été envoyé.");

        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"inconnu@example.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Si un compte correspond à cette adresse, un lien de réinitialisation lui a été envoyé."));
    }

    @Test
    void resetPassword_refuseUneRequeteSansJeton() throws Exception {
        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"\",\"newPassword\":\"nouveauMotDePasse123\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void login_identifiantsValides_retourneTokenEtRolePuisOuvreSession() throws Exception {
        User client = new User();
        client.setId(1L);
        client.setNom("Dupont");
        client.setPrenom("Jean");
        client.setEmail("client@calmaspace.com");
        client.setPassword(new BCryptPasswordEncoder().encode("Password123!"));
        client.setRole(Role.CLIENT);
        client.setProfilType("Standard");

        when(userRepository.findByEmailIgnoreCase("client@calmaspace.com"))
                .thenReturn(Optional.of(client));

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "client@calmaspace.com",
                                  "password": "Password123!"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.role").value("CLIENT"))
                .andExpect(jsonPath("$.email").value("client@calmaspace.com"))
                .andExpect(jsonPath("$.nom").value("Dupont"))
                .andExpect(jsonPath("$.prenom").value("Jean"))
                .andReturn();

        String body = result.getResponse().getContentAsString();
        String token = body.replaceAll(".*\"token\":\"([^\"]+)\".*", "$1");
        assertThat(jwtService.isTokenValid(token, "client@calmaspace.com")).isTrue();

        // Vérifie que la session JWT permet d'accéder aux fonctions protégées du rôle
        mockMvc.perform(get("/api/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("client@calmaspace.com"))
                .andExpect(jsonPath("$.role").value("CLIENT"));
    }

    @Test
    void login_emailInconnuEtMotDePasseErrone_retournentMemeMessageGenerique() throws Exception {
        User client = new User();
        client.setId(1L);
        client.setNom("Dupont");
        client.setPrenom("Jean");
        client.setEmail("client@calmaspace.com");
        client.setPassword(new BCryptPasswordEncoder().encode("Password123!"));
        client.setRole(Role.CLIENT);

        when(userRepository.findByEmailIgnoreCase("inconnu@calmaspace.com"))
                .thenReturn(Optional.empty());
        when(userRepository.findByEmailIgnoreCase("client@calmaspace.com"))
                .thenReturn(Optional.of(client));

        // CA2 : email inconnu -> message générique
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "inconnu@calmaspace.com",
                                  "password": "Password123!"
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Email ou mot de passe incorrect"));

        // CA2 : mot de passe erroné -> exactement le même message générique
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "client@calmaspace.com",
                                  "password": "MauvaisPassword!"
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Email ou mot de passe incorrect"));
    }

    @Test
    void routesProtegees_sansSessionOuTokenInvalide_retournent401() throws Exception {
        mockMvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/salles/disponibles")
                        .param("date", "2026-12-10")
                        .param("heureDebut", "09:00")
                        .param("heureFin", "11:00")
                        .param("personnes", "1"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/suivi/reservations")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/paiements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/agents")).andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/me")
                        .header("Authorization", "Bearer token-invalide"))
                .andExpect(status().isUnauthorized());
    }
}
