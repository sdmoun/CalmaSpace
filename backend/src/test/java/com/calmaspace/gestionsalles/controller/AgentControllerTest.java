package com.calmaspace.gestionsalles.controller;

import com.calmaspace.gestionsalles.config.SecurityConfig;
import com.calmaspace.gestionsalles.dto.CreateAgentRequest;
import com.calmaspace.gestionsalles.dto.RecuPaiementResponse;
import com.calmaspace.gestionsalles.exception.EmailAlreadyUsedException;
import com.calmaspace.gestionsalles.model.Role;
import com.calmaspace.gestionsalles.model.User;
import com.calmaspace.gestionsalles.security.JwtAuthFilter;
import com.calmaspace.gestionsalles.security.JwtService;
import com.calmaspace.gestionsalles.security.RestAccessDeniedHandler;
import com.calmaspace.gestionsalles.security.RestAuthenticationEntryPoint;
import com.calmaspace.gestionsalles.security.UserDetailsServiceImpl;
import com.calmaspace.gestionsalles.service.AgentService;
import com.calmaspace.gestionsalles.service.PaiementService;
import com.calmaspace.gestionsalles.service.ReservationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests WebMvc et sécurité pour {@link AgentController} et la séparation des rôles agents.
 */
@WebMvcTest({AgentController.class, SuiviController.class, PaiementController.class})
@Import({
        SecurityConfig.class,
        JwtAuthFilter.class,
        RestAccessDeniedHandler.class,
        RestAuthenticationEntryPoint.class
})
class AgentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AgentService agentService;

    @MockitoBean
    private ReservationService reservationService;

    @MockitoBean
    private PaiementService paiementService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsServiceImpl userDetailsService;

    @Test
    @WithMockUser(roles = "GERANT")
    void createAgent_enTantQueGerant_retourne201EtAgentCree() throws Exception {
        User agent = new User();
        agent.setId(10L);
        agent.setNom("Martin");
        agent.setPrenom("Lea");
        agent.setEmail("lea.martin@calmaspace.com");
        agent.setRole(Role.AGENT_SUIVI);

        when(agentService.creerAgent(any(CreateAgentRequest.class))).thenReturn(agent);

        mockMvc.perform(post("/api/agents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nom": "Martin",
                                  "prenom": "Lea",
                                  "email": "lea.martin@calmaspace.com",
                                  "password": "Password123!",
                                  "role": "AGENT_SUIVI"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.nom").value("Martin"))
                .andExpect(jsonPath("$.prenom").value("Lea"))
                .andExpect(jsonPath("$.email").value("lea.martin@calmaspace.com"))
                .andExpect(jsonPath("$.role").value("AGENT_SUIVI"))
                .andExpect(jsonPath("$.roleLabel").value("Agent de suivi"));
    }

    @Test
    @WithMockUser(roles = "GERANT")
    void listAgents_enTantQueGerant_retourne200() throws Exception {
        User suivi = new User();
        suivi.setId(1L);
        suivi.setNom("Martin");
        suivi.setPrenom("Lea");
        suivi.setEmail("suivi@calmaspace.com");
        suivi.setRole(Role.AGENT_SUIVI);

        User paiement = new User();
        paiement.setId(2L);
        paiement.setNom("Bernard");
        paiement.setPrenom("Marc");
        paiement.setEmail("paiement@calmaspace.com");
        paiement.setRole(Role.AGENT_PAIEMENT);

        when(agentService.listerAgents()).thenReturn(List.of(paiement, suivi));

        mockMvc.perform(get("/api/agents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].role").value("AGENT_PAIEMENT"))
                .andExpect(jsonPath("$[1].role").value("AGENT_SUIVI"));
    }

    @Test
    @WithMockUser(roles = "GERANT")
    void createAgent_emailDejaUtilise_retourne409() throws Exception {
        when(agentService.creerAgent(any(CreateAgentRequest.class)))
                .thenThrow(new EmailAlreadyUsedException("Cet email est déjà utilisé."));

        mockMvc.perform(post("/api/agents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nom": "Martin",
                                  "prenom": "Lea",
                                  "email": "suivi@calmaspace.com",
                                  "password": "Password123!",
                                  "role": "AGENT_SUIVI"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Cet email est déjà utilisé."));
    }

    @Test
    @WithMockUser(roles = "CLIENT")
    void createAgent_enTantQueClient_retourne403() throws Exception {
        mockMvc.perform(post("/api/agents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nom": "Martin",
                                  "prenom": "Lea",
                                  "email": "nouveau@calmaspace.com",
                                  "password": "Password123!",
                                  "role": "AGENT_SUIVI"
                                }
                                """))
                .andExpect(status().isForbidden());
    }

    // Corps valide pour EnregistrerPaiementRequest : un corps vide ("{}") échoue la validation
    // @Valid AVANT que @PreAuthorize ne soit évalué, et renvoie 400 au lieu du 403/201 attendu ici.
    private static final String PAIEMENT_BODY_VALIDE =
            "{\"reservationId\":1,\"montant\":10,\"modePaiement\":\"ESPECES\"}";

    @Test
    @WithMockUser(roles = "AGENT_SUIVI")
    void agentSuivi_accedeAuSuiviMaisPasAuxPaiementsNiAuxAgents() throws Exception {
        mockMvc.perform(get("/api/suivi/reservations"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/paiements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PAIEMENT_BODY_VALIDE))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/agents"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "AGENT_PAIEMENT")
    void agentPaiement_accedeAuxPaiementsMaisPasAuSuiviNiAuxAgents() throws Exception {
        when(paiementService.enregistrerPaiement(any())).thenReturn(new RecuPaiementResponse(
                1L, "REC-TEST", null, "Martin Lea", "lea.martin@calmaspace.com", "Salle Test",
                null, null, null, new java.math.BigDecimal("10"), "Espèces"));

        mockMvc.perform(post("/api/paiements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PAIEMENT_BODY_VALIDE))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/suivi/reservations"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/agents"))
                .andExpect(status().isForbidden());
    }

    @Test
    void createAgent_nonConnecte_retourne401() throws Exception {
        mockMvc.perform(post("/api/agents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }
}
