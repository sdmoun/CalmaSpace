package com.calmaspace.gestionsalles.controller;

import com.calmaspace.gestionsalles.config.SecurityConfig;
import com.calmaspace.gestionsalles.dto.SalleRequest;
import com.calmaspace.gestionsalles.dto.TarifResponse;
import com.calmaspace.gestionsalles.exception.NomSalleDejaUtiliseException;
import com.calmaspace.gestionsalles.exception.SalleIntrouvableException;
import com.calmaspace.gestionsalles.model.Salle;
import com.calmaspace.gestionsalles.model.TypeSalle;
import com.calmaspace.gestionsalles.security.JwtAuthFilter;
import com.calmaspace.gestionsalles.security.JwtService;
import com.calmaspace.gestionsalles.security.RestAccessDeniedHandler;
import com.calmaspace.gestionsalles.security.RestAuthenticationEntryPoint;
import com.calmaspace.gestionsalles.security.UserDetailsServiceImpl;
import com.calmaspace.gestionsalles.service.SalleService;
import com.calmaspace.gestionsalles.service.TarifService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.LocalTime;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests WebMvc et sécurité pour {@link SalleController}.
 */
@WebMvcTest(SalleController.class)
@Import({
        SecurityConfig.class,
        JwtAuthFilter.class,
        RestAccessDeniedHandler.class,
        RestAuthenticationEntryPoint.class
})
class SalleControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SalleService salleService;

    @MockitoBean
    private TarifService tarifService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsServiceImpl userDetailsService;

    @Test
    @WithMockUser(roles = "GERANT")
    void listSalles_enTantQueGerant_retourne200EtListeSalles() throws Exception {
        Salle boxAlpha = new Salle("Box Alpha", TypeSalle.BOX_INDIVIDUEL, 1, Set.of("Prise USB-C", "Écran"));
        boxAlpha.setId(1L);

        Salle salleZenith = new Salle("Salle Zénith", TypeSalle.SALLE_DE_FORMATION, 20, Set.of("Vidéoprojecteur"));
        salleZenith.setId(2L);
        salleZenith.setActive(false);

        when(salleService.listerToutes()).thenReturn(List.of(boxAlpha, salleZenith));

        mockMvc.perform(get("/api/salles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].nom").value("Box Alpha"))
                .andExpect(jsonPath("$[0].type").value("Box individuel"))
                .andExpect(jsonPath("$[0].capacite").value(1))
                .andExpect(jsonPath("$[0].equipements[0]").value("Prise USB-C"))
                .andExpect(jsonPath("$[0].equipements[1]").value("Écran"))
                .andExpect(jsonPath("$[0].active").value(true))
                .andExpect(jsonPath("$[1].id").value(2))
                .andExpect(jsonPath("$[1].nom").value("Salle Zénith"))
                .andExpect(jsonPath("$[1].type").value("Salle de formation"))
                .andExpect(jsonPath("$[1].capacite").value(20))
                .andExpect(jsonPath("$[1].equipements[0]").value("Vidéoprojecteur"))
                .andExpect(jsonPath("$[1].active").value(false));
    }

    @Test
    @WithMockUser(roles = "GERANT")
    void listSalles_listeVide_retourne200EtTableauVide() throws Exception {
        when(salleService.listerToutes()).thenReturn(List.of());

        mockMvc.perform(get("/api/salles"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    @WithMockUser(roles = "CLIENT")
    void listSalles_enTantQueClient_retourne403() throws Exception {
        mockMvc.perform(get("/api/salles"))
                .andExpect(status().isForbidden());
    }

    @Test
    void listSalles_nonConnecte_retourne401() throws Exception {
        mockMvc.perform(get("/api/salles"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "GERANT")
    void getSalle_enTantQueGerant_retourne200() throws Exception {
        Salle salle = new Salle("Box Alpha", TypeSalle.BOX_INDIVIDUEL, 1, Set.of("Écran"));
        salle.setId(1L);

        when(salleService.trouverParId(1L)).thenReturn(salle);

        mockMvc.perform(get("/api/salles/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.nom").value("Box Alpha"))
                .andExpect(jsonPath("$.type").value("Box individuel"));
    }

    @Test
    @WithMockUser(roles = "CLIENT")
    void getSalleDetails_enTantQueClient_retourneLesCaracteristiques() throws Exception {
        Salle salle = new Salle("Salle Orion", TypeSalle.SALLE_DE_REUNION, 12,
                Set.of("Tableau blanc", "Visioconférence"));
        salle.setId(5L);
        when(salleService.trouverDetailsActifs(5L)).thenReturn(salle);
        when(tarifService.trouverParType(TypeSalle.SALLE_DE_REUNION)).thenReturn(new TarifResponse(
                TypeSalle.SALLE_DE_REUNION,
                "Salle de réunion",
                new BigDecimal("30.000"),
                new BigDecimal("180.000"),
                "TND"
        ));

        mockMvc.perform(get("/api/salles/5/details"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.nom").value("Salle Orion"))
                .andExpect(jsonPath("$.type").value("Salle de réunion"))
                .andExpect(jsonPath("$.capacite").value(12))
                .andExpect(jsonPath("$.equipements.length()").value(2))
                .andExpect(jsonPath("$.tarif.tarifHoraire").value(30.0))
                .andExpect(jsonPath("$.tarif.tarifJournalier").value(180.0))
                .andExpect(jsonPath("$.tarif.devise").value("TND"));
    }

    @Test
    @WithMockUser(roles = "GERANT")
    void getSalleDetails_enTantQueGerant_retourne403() throws Exception {
        mockMvc.perform(get("/api/salles/5/details"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "CLIENT")
    void getSalleDetails_salleInactiveOuInexistante_retourne404() throws Exception {
        when(salleService.trouverDetailsActifs(999L))
                .thenThrow(new SalleIntrouvableException("Salle introuvable"));

        mockMvc.perform(get("/api/salles/999/details"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Salle introuvable"));
    }

    @Test
    @WithMockUser(roles = "GERANT")
    void updateSalle_enTantQueGerant_retourne200EtSalleModifiee() throws Exception {
        Salle salleModifiee = new Salle(
                "Salle Horizon",
                TypeSalle.SALLE_DE_REUNION,
                12,
                Set.of("Tableau blanc", "Visioconférence")
        );
        salleModifiee.setId(1L);
        salleModifiee.setActive(false);

        when(salleService.modifier(eq(1L), any(SalleRequest.class))).thenReturn(salleModifiee);

        mockMvc.perform(put("/api/salles/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nom": "Salle Horizon",
                                  "type": "SALLE_DE_REUNION",
                                  "capacite": 12,
                                  "equipements": ["Tableau blanc", "Visioconférence"],
                                  "active": false
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.nom").value("Salle Horizon"))
                .andExpect(jsonPath("$.type").value("Salle de réunion"))
                .andExpect(jsonPath("$.capacite").value(12))
                .andExpect(jsonPath("$.equipements[0]").value("Tableau blanc"))
                .andExpect(jsonPath("$.equipements[1]").value("Visioconférence"))
                .andExpect(jsonPath("$.active").value(false));
    }

    /**
     * Régression : le formulaire React (ModifierSallePage) n'envoie PAS "active",
     * car le statut se change via PATCH /{id}/statut. Ce corps doit être accepté (pas de "JSON mal formé").
     */
    @Test
    @WithMockUser(roles = "GERANT")
    void updateSalle_sansChampActive_commeLeFormulaire_retourne200() throws Exception {
        Salle salleModifiee = new Salle("Salle Horizon", TypeSalle.SALLE_DE_REUNION, 12, Set.of("Tableau blanc"));
        salleModifiee.setId(1L);
        when(salleService.modifier(eq(1L), any(SalleRequest.class))).thenReturn(salleModifiee);

        mockMvc.perform(put("/api/salles/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nom": "Salle Horizon",
                                  "type": "SALLE_DE_REUNION",
                                  "capacite": 12,
                                  "equipements": ["Tableau blanc"]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nom").value("Salle Horizon"));
    }

    @Test
    @WithMockUser(roles = "GERANT")
    void updateSalle_nomDuplique_retourne409() throws Exception {
        when(salleService.modifier(eq(1L), any(SalleRequest.class)))
                .thenThrow(new NomSalleDejaUtiliseException("Une salle porte déjà ce nom"));

        mockMvc.perform(put("/api/salles/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nom": "Box Alpha",
                                  "type": "BOX_INDIVIDUEL",
                                  "capacite": 2,
                                  "equipements": [],
                                  "active": true
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Une salle porte déjà ce nom"));
    }

    @Test
    @WithMockUser(roles = "GERANT")
    void updateSalle_capaciteZero_retourne400() throws Exception {
        mockMvc.perform(put("/api/salles/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nom": "Salle Test",
                                  "type": "SALLE_DE_GROUPE",
                                  "capacite": 0,
                                  "equipements": [],
                                  "active": true
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Validation echouee"))
                .andExpect(jsonPath("$.fields.capacite").exists());
    }

    @Test
    @WithMockUser(roles = "CLIENT")
    void updateSalle_enTantQueClient_retourne403() throws Exception {
        mockMvc.perform(put("/api/salles/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nom": "Salle Test",
                                  "type": "SALLE_DE_GROUPE",
                                  "capacite": 4,
                                  "equipements": [],
                                  "active": true
                                }
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void updateSalle_nonConnecte_retourne401() throws Exception {
        mockMvc.perform(put("/api/salles/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nom": "Salle Test",
                                  "type": "SALLE_DE_GROUPE",
                                  "capacite": 4,
                                  "equipements": [],
                                  "active": true
                                }
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "GERANT")
    void updateSalle_idInconnu_retourne404() throws Exception {
        when(salleService.modifier(eq(999L), any(SalleRequest.class)))
                .thenThrow(new SalleIntrouvableException("Salle introuvable"));

        mockMvc.perform(put("/api/salles/999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nom": "Salle Inconnue",
                                  "type": "SALLE_DE_GROUPE",
                                  "capacite": 4,
                                  "equipements": [],
                                  "active": true
                                }
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Salle introuvable"));
    }

    @Test
    @WithMockUser(roles = "CLIENT")
    void searchDisponibles_enTantQueClientAvecFiltres_retourne200EtResultatsFiltres() throws Exception {
        Salle salleOrion = new Salle(
                "Salle Orion",
                TypeSalle.SALLE_DE_REUNION,
                12,
                Set.of("Tableau blanc", "Visioconférence")
        );
        salleOrion.setId(5L);

        when(salleService.rechercherDisponibles(
                LocalDate.of(2026, 12, 10),
                LocalTime.of(9, 0),
                LocalTime.of(11, 0),
                4,
                TypeSalle.SALLE_DE_REUNION,
                List.of("Visioconférence")
        )).thenReturn(List.of(salleOrion));

        mockMvc.perform(get("/api/salles/disponibles")
                        .param("date", "2026-12-10")
                        .param("heureDebut", "09:00")
                        .param("heureFin", "11:00")
                        .param("personnes", "4")
                        .param("type", "SALLE_DE_REUNION")
                        .param("equipements", "Visioconférence"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(5))
                .andExpect(jsonPath("$[0].nom").value("Salle Orion"))
                .andExpect(jsonPath("$[0].type").value("Salle de réunion"));
    }

    @Test
    @WithMockUser(roles = "AGENT_SUIVI")
    void searchDisponibles_enTantQueAgentSuivi_retourne200() throws Exception {
        // US-2.3 DÉCISION 1 : l'agent de suivi peut désormais rechercher les salles disponibles.
        Salle salleOrion = new Salle(
                "Salle Orion",
                TypeSalle.SALLE_DE_REUNION,
                12,
                Set.of("Tableau blanc", "Visioconférence")
        );
        salleOrion.setId(5L);

        when(salleService.rechercherDisponibles(
                LocalDate.of(2026, 12, 10),
                LocalTime.of(9, 0),
                LocalTime.of(11, 0),
                4,
                null,
                null
        )).thenReturn(List.of(salleOrion));

        mockMvc.perform(get("/api/salles/disponibles")
                        .param("date", "2026-12-10")
                        .param("heureDebut", "09:00")
                        .param("heureFin", "11:00")
                        .param("personnes", "4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(5))
                .andExpect(jsonPath("$[0].nom").value("Salle Orion"))
                .andExpect(jsonPath("$[0].type").value("Salle de réunion"));
    }

    @Test
    @WithMockUser(roles = "CLIENT")
    void listEquipements_enTantQueClient_retourne200() throws Exception {
        when(salleService.listerEquipementsDisponibles())
                .thenReturn(List.of("Tableau blanc", "Visioconférence"));

        mockMvc.perform(get("/api/salles/equipements"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0]").value("Tableau blanc"));
    }

    @Test
    @WithMockUser(roles = "AGENT_SUIVI")
    void listEquipements_enTantQueAgentSuivi_retourne200() throws Exception {
        // US-2.3 DÉCISION 1 : l'agent de suivi peut désormais consulter la liste des équipements.
        when(salleService.listerEquipementsDisponibles())
                .thenReturn(List.of("Tableau blanc", "Visioconférence"));

        mockMvc.perform(get("/api/salles/equipements"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0]").value("Tableau blanc"));
    }
}
