package com.calmaspace.gestionsalles.controller;

import com.calmaspace.gestionsalles.model.Salle;
import com.calmaspace.gestionsalles.model.TypeSalle;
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

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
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

    // ---------- GDS-73 / CA3 : unicité du nom via l'API ----------

    @ParameterizedTest
    @ValueSource(strings = {"Salle Integration", "salle integration", " Salle Integration ", "SALLE   INTEGRATION"})
    @WithMockUser(roles = "GERANT")
    void ajoutDUnNomDejaUtilise_refuse409EtNombreDeSallesInchange(String nomEnDouble) throws Exception {
        mockMvc.perform(post("/api/salles").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nom\":\"Salle Integration\",\"type\":\"SALLE_DE_GROUPE\",\"capacite\":4}"))
                .andExpect(status().isCreated());
        long avant = salleRepository.count();

        mockMvc.perform(post("/api/salles").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nom\":\"" + nomEnDouble + "\",\"type\":\"SALLE_DE_REUNION\",\"capacite\":6}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value(startsWith("Une salle porte déjà ce nom")));

        assertThat(salleRepository.count()).isEqualTo(avant);
    }

    @Test
    @WithMockUser(roles = "GERANT")
    void ajoutDUnNomDejaPrisParUneSalleDuSeeder_refuse409() throws Exception {
        // "Box Alpha" est créée par DataSeeder au démarrage
        mockMvc.perform(post("/api/salles").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nom\":\"box alpha\",\"type\":\"BOX_INDIVIDUEL\",\"capacite\":1}"))
                .andExpect(status().isConflict());
    }

    // ---------- GDS-73 / CA4 : enregistrée, listée, proposée à la réservation ----------

    @Test
    void salleAjouteeParLeGerant_estEnregistreeListeeEtProposeeALaReservation() throws Exception {
        String tokenGerant = connexion("gerant@calmaspace.com");

        String reponse = mockMvc.perform(post("/api/salles")
                        .header("Authorization", "Bearer " + tokenGerant)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nom":"  Salle   Integration ","type":"SALLE_DE_REUNION","capacite":9,
                                 "equipements":["Visioconférence","tableau blanc"]}
                                """))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Integer id = JsonPath.read(reponse, "$.id");

        // 1) Enregistrée en base avec toutes ses données (nom nettoyé, libellés officiels)
        Salle enBase = salleRepository.findById(id.longValue()).orElseThrow();
        assertThat(enBase.getNom()).isEqualTo("Salle Integration");
        assertThat(enBase.getType()).isEqualTo(TypeSalle.SALLE_DE_REUNION);
        assertThat(enBase.getCapacite()).isEqualTo(9);
        assertThat(enBase.getEquipements()).containsExactlyInAnyOrder("Visioconférence", "Tableau blanc");
        assertThat(enBase.isActive()).isTrue();

        // 2) Visible dans la liste des salles du gérant
        mockMvc.perform(get("/api/salles").header("Authorization", "Bearer " + tokenGerant))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + id + ")].nom").value(hasItem("Salle Integration")));

        // 3) Proposée à un client qui cherche une salle pour réserver
        String tokenClient = connexion("client@calmaspace.com");
        mockMvc.perform(get("/api/salles/disponibles")
                        .header("Authorization", "Bearer " + tokenClient)
                        .param("date", LocalDate.now().plusDays(3).toString())
                        .param("heureDebut", "09:00")
                        .param("heureFin", "10:00")
                        .param("personnes", "9"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + id + ")].nom").value(hasItem("Salle Integration")));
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
