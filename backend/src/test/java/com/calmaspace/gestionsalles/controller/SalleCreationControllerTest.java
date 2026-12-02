package com.calmaspace.gestionsalles.controller;

import com.calmaspace.gestionsalles.config.SecurityConfig;
import com.calmaspace.gestionsalles.exception.NomSalleDejaUtiliseException;
import com.calmaspace.gestionsalles.model.Equipement;
import com.calmaspace.gestionsalles.model.Salle;
import com.calmaspace.gestionsalles.model.TypeSalle;
import com.calmaspace.gestionsalles.security.JwtAuthFilter;
import com.calmaspace.gestionsalles.security.JwtService;
import com.calmaspace.gestionsalles.security.RestAccessDeniedHandler;
import com.calmaspace.gestionsalles.security.RestAuthenticationEntryPoint;
import com.calmaspace.gestionsalles.security.UserDetailsServiceImpl;
import com.calmaspace.gestionsalles.service.SalleService;
import com.calmaspace.gestionsalles.service.SalleValidator;
import com.calmaspace.gestionsalles.service.TarifService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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

    // ---------- GDS-72 : ajout réservé au gérant (appel direct à l'API) ----------

    private static final String SALLE_VALIDE_JSON = """
            {"nom":"Salle Nova","type":"SALLE_DE_REUNION","capacite":8,"equipements":["Tableau blanc"]}
            """;

    @ParameterizedTest
    @ValueSource(strings = {"CLIENT", "AGENT_SUIVI", "AGENT_PAIEMENT"})
    void createSalle_roleNonGerant_retourne403AvecMessageEtNEnregistreRien(String role) throws Exception {
        mockMvc.perform(post("/api/salles")
                        .with(user("utilisateur@test.com").roles(role))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(SALLE_VALIDE_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Acces refuse"))
                .andExpect(jsonPath("$.message").value(
                        "Vous n'avez pas les droits pour acceder a cette ressource."));

        verifyNoInteractions(salleService);
    }

    @Test
    void createSalle_nonConnecte_retourne401EtNEnregistreRien() throws Exception {
        mockMvc.perform(post("/api/salles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(SALLE_VALIDE_JSON))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(salleService);
    }

    @Test
    void createSalle_roleNonGerantAvecDonneesInvalides_retourne403AvantToutControle() throws Exception {
        // La sécurité passe AVANT la validation : un non-gérant n'apprend rien sur les règles
        mockMvc.perform(post("/api/salles")
                        .with(user("client@test.com").roles("CLIENT"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nom\":\"\"}"))
                .andExpect(status().isForbidden());
    }

    // ---------- GDS-73 : enregistrement ----------

    @Test
    @WithMockUser(roles = "GERANT")
    void createSalle_enTantQueGerant_retourne201AvecLaSalleCreeeEtLocation() throws Exception {
        Salle creee = new Salle("Salle Nova", TypeSalle.SALLE_DE_REUNION, 8, Set.of("Tableau blanc"));
        creee.setId(42L);
        when(salleService.creer(any(SalleValidator.SalleValidee.class))).thenReturn(creee);

        mockMvc.perform(post("/api/salles").contentType(MediaType.APPLICATION_JSON).content(SALLE_VALIDE_JSON))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/api/salles/42")))
                .andExpect(jsonPath("$.id").value(42))
                .andExpect(jsonPath("$.nom").value("Salle Nova"))
                .andExpect(jsonPath("$.type").value("Salle de réunion"))
                .andExpect(jsonPath("$.capacite").value(8))
                .andExpect(jsonPath("$.equipements[0]").value("Tableau blanc"))
                .andExpect(jsonPath("$.active").value(true));

        // Le service reçoit des données déjà validées et nettoyées
        ArgumentCaptor<SalleValidator.SalleValidee> captor = ArgumentCaptor.forClass(SalleValidator.SalleValidee.class);
        verify(salleService).creer(captor.capture());
        assertThat(captor.getValue().nom()).isEqualTo("Salle Nova");
        assertThat(captor.getValue().type()).isEqualTo(TypeSalle.SALLE_DE_REUNION);
        assertThat(captor.getValue().capacite()).isEqualTo(8);
        assertThat(captor.getValue().equipements()).containsExactly("Tableau blanc");
    }

    @Test
    @WithMockUser(roles = "GERANT")
    void createSalle_nomDejaUtilise_retourne409AvecMessageSurLeNom() throws Exception {
        when(salleService.creer(any(SalleValidator.SalleValidee.class)))
                .thenThrow(new NomSalleDejaUtiliseException("Une salle porte déjà ce nom : Salle Nova"));

        mockMvc.perform(post("/api/salles").contentType(MediaType.APPLICATION_JSON).content(SALLE_VALIDE_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Une salle porte déjà ce nom : Salle Nova"));
    }

    // ---------- GDS-71 / CA2 : validation au niveau HTTP ----------

    /**
     * Chaque ligne : corps JSON envoyé | champ en erreur | message attendu.
     * Le JSON est écrit "à la main" pour tester ce que Jackson reçoit réellement
     * (ex : 2.5 ou "abc" pour la capacité).
     */
    @ParameterizedTest(name = "[{index}] {1} -> {2}")
    @CsvSource(delimiter = '|', textBlock = """
            {"nom":"",       "type":"SALLE_DE_GROUPE", "capacite":4}       | nom         | Le nom de la salle est obligatoire
            {"nom":"   ",    "type":"SALLE_DE_GROUPE", "capacite":4}       | nom         | Le nom de la salle est obligatoire
            {"nom":"Salle X",                          "capacite":4}       | type        | Le type de salle est obligatoire
            {"nom":"Salle X","type":"CUISINE",         "capacite":4}       | type        | Type de salle inconnu : CUISINE
            {"nom":"Salle X","type":"SALLE_DE_GROUPE"}                     | capacite    | La capacité est obligatoire
            {"nom":"Salle X","type":"SALLE_DE_GROUPE", "capacite":0}       | capacite    | La capacité doit être un entier strictement positif
            {"nom":"Salle X","type":"SALLE_DE_GROUPE", "capacite":-1}      | capacite    | La capacité doit être un entier strictement positif
            {"nom":"Salle X","type":"SALLE_DE_GROUPE", "capacite":2.5}     | capacite    | La capacité doit être un nombre entier
            {"nom":"Salle X","type":"SALLE_DE_GROUPE", "capacite":"abc"}   | capacite    | La capacité doit être un nombre entier
            {"nom":"Salle X","type":"SALLE_DE_GROUPE", "capacite":4, "equipements":["Laser"]} | equipements | Équipement inconnu : Laser
            """)
    @WithMockUser(roles = "GERANT")
    void createSalle_champInvalide_retourne400AvecMessageSurLeChamp(String json, String champ, String message)
            throws Exception {
        mockMvc.perform(post("/api/salles").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Validation echouee"))
                .andExpect(jsonPath("$.fields." + champ).value(message));

        // La donnée invalide n'atteint jamais la couche service
        verifyNoInteractions(salleService);
    }

    @Test
    @WithMockUser(roles = "GERANT")
    void createSalle_jsonMalForme_retourne400AvecMessageClair() throws Exception {
        mockMvc.perform(post("/api/salles").contentType(MediaType.APPLICATION_JSON).content("{\"nom\": "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Requête invalide : le corps JSON est mal formé"));

        verifyNoInteractions(salleService);
    }
}
