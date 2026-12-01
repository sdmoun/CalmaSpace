package com.calmaspace.gestionsalles.controller;

import com.calmaspace.gestionsalles.config.SecurityConfig;
import com.calmaspace.gestionsalles.dto.SalleRequest;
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
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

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
}
