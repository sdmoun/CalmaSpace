package com.calmaspace.gestionsalles.controller;

import com.calmaspace.gestionsalles.config.SecurityConfig;
import com.calmaspace.gestionsalles.model.Equipement;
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
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * US3.1 : tests WebMvc et sécurité de l'ajout d'une salle (POST /api/salles)
 * et du référentiel utilisé par le formulaire.
 */
@WebMvcTest(SalleController.class)
@Import({
        SecurityConfig.class,
        JwtAuthFilter.class,
        RestAccessDeniedHandler.class,
        RestAuthenticationEntryPoint.class
})
class SalleCreationControllerTest {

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

    // ---------- GDS-69 : référentiel (types + équipements) ----------

    @Test
    @WithMockUser(roles = "GERANT")
    void referentiel_enTantQueGerant_retourneTypesEtEquipementsDepuisLesEnums() throws Exception {
        mockMvc.perform(get("/api/salles/referentiel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.types.length()").value(TypeSalle.values().length))
                .andExpect(jsonPath("$.types[0].code").value("BOX_INDIVIDUEL"))
                .andExpect(jsonPath("$.types[0].libelle").value("Box individuel"))
                .andExpect(jsonPath("$.equipements.length()").value(Equipement.values().length))
                .andExpect(jsonPath("$.equipements[0]").value(Equipement.values()[0].getLibelle()));
    }

    @Test
    @WithMockUser(roles = "CLIENT")
    void referentiel_enTantQueClient_retourne403() throws Exception {
        mockMvc.perform(get("/api/salles/referentiel"))
                .andExpect(status().isForbidden());
    }
}
