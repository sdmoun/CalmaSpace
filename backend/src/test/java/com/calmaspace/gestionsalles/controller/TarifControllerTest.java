package com.calmaspace.gestionsalles.controller;

import com.calmaspace.gestionsalles.config.SecurityConfig;
import com.calmaspace.gestionsalles.dto.TarifResponse;
import com.calmaspace.gestionsalles.model.TypeSalle;
import com.calmaspace.gestionsalles.security.JwtAuthFilter;
import com.calmaspace.gestionsalles.security.JwtService;
import com.calmaspace.gestionsalles.security.RestAccessDeniedHandler;
import com.calmaspace.gestionsalles.security.RestAuthenticationEntryPoint;
import com.calmaspace.gestionsalles.security.UserDetailsServiceImpl;
import com.calmaspace.gestionsalles.service.TarifService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TarifController.class)
@Import({
        SecurityConfig.class,
        JwtAuthFilter.class,
        RestAccessDeniedHandler.class,
        RestAuthenticationEntryPoint.class
})
class TarifControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TarifService tarifService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsServiceImpl userDetailsService;

    @Test
    @WithMockUser(roles = "GERANT")
    void listTarifs_gerantVoitLesTarifsEnTnd() throws Exception {
        when(tarifService.listerTarifs()).thenReturn(List.of(new TarifResponse(
                TypeSalle.SALLE_DE_REUNION,
                "Salle de réunion",
                new BigDecimal("30.000"),
                new BigDecimal("180.000"),
                "TND"
        )));

        mockMvc.perform(get("/api/tarifs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].typeSalle").value("SALLE_DE_REUNION"))
                .andExpect(jsonPath("$[0].tarifHoraire").value(30.0))
                .andExpect(jsonPath("$[0].tarifJournalier").value(180.0))
                .andExpect(jsonPath("$[0].devise").value("TND"));
    }

    @Test
    @WithMockUser(roles = "GERANT")
    void modifierTarif_gerantPeutMettreAJourLesDeuxMontants() throws Exception {
        when(tarifService.modifierTarif(eq(TypeSalle.BOX_INDIVIDUEL), any())).thenReturn(new TarifResponse(
                TypeSalle.BOX_INDIVIDUEL,
                "Box individuel",
                new BigDecimal("12.500"),
                new BigDecimal("60.000"),
                "TND"
        ));

        mockMvc.perform(put("/api/tarifs/BOX_INDIVIDUEL")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tarifHoraire":12.500,"tarifJournalier":60.000}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tarifHoraire").value(12.5))
                .andExpect(jsonPath("$.tarifJournalier").value(60.0));
    }

    @Test
    @WithMockUser(roles = "CLIENT")
    void modifierTarif_clientNePeutPasChangerLesPrix() throws Exception {
        mockMvc.perform(put("/api/tarifs/BOX_INDIVIDUEL")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tarifHoraire":12,"tarifJournalier":60}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "CLIENT")
    void listTarifs_clientNePeutPasConsulter() throws Exception {
        mockMvc.perform(get("/api/tarifs"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "AGENT_SUIVI")
    void listTarifs_agentSuiviNePeutPasConsulter() throws Exception {
        mockMvc.perform(get("/api/tarifs"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "AGENT_PAIEMENT")
    void listTarifs_agentPaiementPeutConsulterEnLectureSeule() throws Exception {
        when(tarifService.listerTarifs()).thenReturn(List.of(new TarifResponse(
                TypeSalle.SALLE_DE_REUNION,
                "Salle de réunion",
                new BigDecimal("30.000"),
                new BigDecimal("180.000"),
                "TND"
        )));

        mockMvc.perform(get("/api/tarifs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].typeSalle").value("SALLE_DE_REUNION"));
    }

    @Test
    @WithMockUser(roles = "AGENT_PAIEMENT")
    void modifierTarif_agentPaiementNePeutPasChangerLesPrix() throws Exception {
        mockMvc.perform(put("/api/tarifs/BOX_INDIVIDUEL")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tarifHoraire":12,"tarifJournalier":60}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "GERANT")
    void modifierTarif_montantNegatifEstRefuse() throws Exception {
        mockMvc.perform(put("/api/tarifs/BOX_INDIVIDUEL")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tarifHoraire":-1,"tarifJournalier":60}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.tarifHoraire").exists());
    }

    // ---------- US6.1 CA2 : tarifs strictement positifs ----------

    @Test
    @WithMockUser(roles = "GERANT")
    void modifierTarif_montantZeroEstRefuse() throws Exception {
        mockMvc.perform(put("/api/tarifs/BOX_INDIVIDUEL")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tarifHoraire":0,"tarifJournalier":60}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.tarifHoraire").exists());
    }

    @Test
    @WithMockUser(roles = "GERANT")
    void modifierTarif_tarifJournalierZeroEstRefuse() throws Exception {
        mockMvc.perform(put("/api/tarifs/BOX_INDIVIDUEL")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tarifHoraire":10,"tarifJournalier":0}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.tarifJournalier").exists());
    }

    @Test
    @WithMockUser(roles = "GERANT")
    void modifierTarif_champManquantEstRefuse() throws Exception {
        mockMvc.perform(put("/api/tarifs/BOX_INDIVIDUEL")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tarifHoraire":10}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.tarifJournalier").exists());
    }

    @Test
    @WithMockUser(roles = "AGENT_SUIVI")
    void modifierTarif_agentSuiviNePeutPasChangerLesPrix() throws Exception {
        mockMvc.perform(put("/api/tarifs/BOX_INDIVIDUEL")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tarifHoraire":12,"tarifJournalier":60}
                                """))
                .andExpect(status().isForbidden());
    }
}
