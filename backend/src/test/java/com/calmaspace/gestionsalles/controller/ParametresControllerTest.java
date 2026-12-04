package com.calmaspace.gestionsalles.controller;

import com.calmaspace.gestionsalles.config.SecurityConfig;
import com.calmaspace.gestionsalles.dto.ParametresResponse;
import com.calmaspace.gestionsalles.security.JwtAuthFilter;
import com.calmaspace.gestionsalles.security.JwtService;
import com.calmaspace.gestionsalles.security.RestAccessDeniedHandler;
import com.calmaspace.gestionsalles.security.RestAuthenticationEntryPoint;
import com.calmaspace.gestionsalles.security.UserDetailsServiceImpl;
import com.calmaspace.gestionsalles.service.ParametresService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalTime;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ParametresController.class)
@Import({
        SecurityConfig.class,
        JwtAuthFilter.class,
        RestAccessDeniedHandler.class,
        RestAuthenticationEntryPoint.class
})
class ParametresControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ParametresService parametresService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsServiceImpl userDetailsService;

    @Test
    @WithMockUser(roles = "GERANT")
    void getParametres_gerantPeutConsulter() throws Exception {
        when(parametresService.getParametresResponse()).thenReturn(
                new ParametresResponse(LocalTime.of(8, 0), LocalTime.of(22, 0), 120, 15));

        mockMvc.perform(get("/api/parametres"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.heureOuverture").value("08:00:00"))
                .andExpect(jsonPath("$.heureFermeture").value("22:00:00"))
                .andExpect(jsonPath("$.dureeMaxMinutes").value(120))
                .andExpect(jsonPath("$.battementMinutes").value(15));
    }

    @Test
    @WithMockUser(roles = "GERANT")
    void modifierParametres_gerantPeutMettreAJour() throws Exception {
        when(parametresService.modifierParametres(org.mockito.ArgumentMatchers.any())).thenReturn(
                new ParametresResponse(LocalTime.of(9, 0), LocalTime.of(18, 0), 60, 30));

        mockMvc.perform(put("/api/parametres")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"heureOuverture":"09:00","heureFermeture":"18:00","dureeMaxMinutes":60,"battementMinutes":30}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dureeMaxMinutes").value(60))
                .andExpect(jsonPath("$.battementMinutes").value(30));
    }

    @Test
    @WithMockUser(roles = "CLIENT")
    void getParametres_clientEstRefuse() throws Exception {
        mockMvc.perform(get("/api/parametres"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "AGENT_SUIVI")
    void getParametres_agentSuiviEstRefuse() throws Exception {
        mockMvc.perform(get("/api/parametres"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "AGENT_PAIEMENT")
    void modifierParametres_agentPaiementEstRefuse() throws Exception {
        mockMvc.perform(put("/api/parametres")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"heureOuverture":"08:00","heureFermeture":"22:00","dureeMaxMinutes":120,"battementMinutes":15}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "GERANT")
    void modifierParametres_dureeMaxNegative_estRefusee() throws Exception {
        mockMvc.perform(put("/api/parametres")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"heureOuverture":"08:00","heureFermeture":"22:00","dureeMaxMinutes":-1,"battementMinutes":15}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.dureeMaxMinutes").exists());
    }

    @Test
    @WithMockUser(roles = "GERANT")
    void modifierParametres_battementNegatif_estRefuse() throws Exception {
        mockMvc.perform(put("/api/parametres")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"heureOuverture":"08:00","heureFermeture":"22:00","dureeMaxMinutes":120,"battementMinutes":-1}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.battementMinutes").exists());
    }

    @Test
    @WithMockUser(roles = "GERANT")
    void modifierParametres_champsManquants_estRefuse() throws Exception {
        mockMvc.perform(put("/api/parametres")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.heureOuverture").exists())
                .andExpect(jsonPath("$.fields.heureFermeture").exists())
                .andExpect(jsonPath("$.fields.dureeMaxMinutes").exists())
                .andExpect(jsonPath("$.fields.battementMinutes").exists());
    }
}
