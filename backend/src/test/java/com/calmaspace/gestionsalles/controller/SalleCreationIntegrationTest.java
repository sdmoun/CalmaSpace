package com.calmaspace.gestionsalles.controller;

import com.calmaspace.gestionsalles.repository.SalleRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * US3.1 : tests d'intégration de l'ajout d'une salle avec le contexte Spring complet
 * et la vraie base H2 (aucun mock).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SalleCreationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SalleRepository salleRepository;

    /**
     * Connexion RÉELLE via /api/auth/login avec un compte de démonstration (DataSeeder)
     * et renvoie le token JWT obtenu : aucun utilisateur simulé.
     */
    private String connexion(String email) throws Exception {
        String reponse = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"Password123!\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(reponse, "$.token");
    }

    // ---------- GDS-72 : appel direct à l'API avec un vrai token non gérant ----------

    @ParameterizedTest
    @ValueSource(strings = {"client@calmaspace.com", "suivi@calmaspace.com", "paiement@calmaspace.com"})
    void appelDirectALApiAvecVraiTokenNonGerant_refuse403EtAucuneSalleCreee(String email) throws Exception {
        String token = connexion(email);
        long avant = salleRepository.count();

        mockMvc.perform(post("/api/salles")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nom\":\"Salle Pirate\",\"type\":\"SALLE_DE_GROUPE\",\"capacite\":4}"))
                .andExpect(status().isForbidden());

        assertThat(salleRepository.count()).isEqualTo(avant);
    }

    @Test
    void appelDirectALApiAvecTokenInvalide_refuse401() throws Exception {
        mockMvc.perform(post("/api/salles")
                        .header("Authorization", "Bearer faux-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nom\":\"Salle Pirate\",\"type\":\"SALLE_DE_GROUPE\",\"capacite\":4}"))
                .andExpect(status().isUnauthorized());
    }

    // ---------- GDS-71 / CA2 : après un refus, aucune salle n'est créée ----------

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"nom\":\"   \",\"type\":\"SALLE_DE_GROUPE\",\"capacite\":4}",
            "{\"nom\":\"Salle Refus\",\"capacite\":4}",
            "{\"nom\":\"Salle Refus\",\"type\":\"CUISINE\",\"capacite\":4}",
            "{\"nom\":\"Salle Refus\",\"type\":\"SALLE_DE_GROUPE\"}",
            "{\"nom\":\"Salle Refus\",\"type\":\"SALLE_DE_GROUPE\",\"capacite\":0}",
            "{\"nom\":\"Salle Refus\",\"type\":\"SALLE_DE_GROUPE\",\"capacite\":-1}",
            "{\"nom\":\"Salle Refus\",\"type\":\"SALLE_DE_GROUPE\",\"capacite\":2.5}",
            "{\"nom\":\"Salle Refus\",\"type\":\"SALLE_DE_GROUPE\",\"capacite\":\"abc\"}",
            "{\"nom\":\"Salle Refus\",\"type\":\"SALLE_DE_GROUPE\",\"capacite\":4,\"equipements\":[\"Laser\"]}"
    })
    @WithMockUser(roles = "GERANT")
    void ajoutRefusePourValidation_aucuneSalleCreeeEnBase(String json) throws Exception {
        long avant = salleRepository.count();

        mockMvc.perform(post("/api/salles").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isBadRequest());

        assertThat(salleRepository.count()).isEqualTo(avant);
    }
}
