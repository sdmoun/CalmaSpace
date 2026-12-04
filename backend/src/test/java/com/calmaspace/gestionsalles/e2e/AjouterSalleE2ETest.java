package com.calmaspace.gestionsalles.e2e;

import com.calmaspace.gestionsalles.repository.SalleRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * US3.1 / GDS-75 : scénarios de bout en bout côté API.
 * Contexte Spring complet, base H2 réelle, connexion réelle (/api/auth/login + JWT) :
 * AUCUN mock, aucun utilisateur simulé. Chaque test suit le parcours qu'aurait le gérant dans l'interface.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AjouterSalleE2ETest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SalleRepository salleRepository;

    private String connexion(String email) throws Exception {
        String reponse = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"Password123!\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(reponse, "$.token");
    }

    private ResultActions ajouterSalle(String token, String json) throws Exception {
        return mockMvc.perform(post("/api/salles")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    /** Recherche de disponibilité faite par un client avant de réserver. */
    private ResultActions rechercherPourReserver(String tokenClient, int personnes) throws Exception {
        return mockMvc.perform(get("/api/salles/disponibles")
                .header("Authorization", "Bearer " + tokenClient)
                .param("date", LocalDate.now().plusDays(7).toString())
                .param("heureDebut", "14:00")
                .param("heureFin", "16:00")
                .param("personnes", String.valueOf(personnes)));
    }

    @Test
    void scenarioSucces_connexionGerant_formulaire_ajout_succes_visibleDansListeEtReservation() throws Exception {
        // 1. Connexion en tant que gérant
        String tokenGerant = connexion("gerant@calmaspace.com");

        // 2. Ouverture du formulaire : chargement des types et équipements
        mockMvc.perform(get("/api/salles/referentiel").header("Authorization", "Bearer " + tokenGerant))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.types[*].code").value(hasItem("SALLE_DE_FORMATION")))
                .andExpect(jsonPath("$.equipements").value(hasItem("Vidéoprojecteur")));

        // 3. Ajout de la salle -> 4. réponse de succès (201 + salle créée)
        String reponse = ajouterSalle(tokenGerant, """
                {"nom":"Salle Atlas","type":"SALLE_DE_FORMATION","capacite":15,
                 "equipements":["Vidéoprojecteur","Micro"]}
                """)
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.nom").value("Salle Atlas"))
                .andExpect(jsonPath("$.active").value(true))
                .andReturn().getResponse().getContentAsString();
        Integer id = JsonPath.read(reponse, "$.id");

        // 5a. Visible dans la liste des salles du gérant, avec toutes ses données
        mockMvc.perform(get("/api/salles").header("Authorization", "Bearer " + tokenGerant))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + id + ")].type").value(hasItem("Salle de formation")))
                .andExpect(jsonPath("$[?(@.id == " + id + ")].capacite").value(hasItem(15)));

        // 5b. Proposée à la réservation : un client la trouve dans sa recherche...
        String tokenClient = connexion("client@calmaspace.com");
        rechercherPourReserver(tokenClient, 15)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].nom").value(hasItem("Salle Atlas")));

        // ... et peut consulter sa fiche avant de réserver
        mockMvc.perform(get("/api/salles/" + id + "/details").header("Authorization", "Bearer " + tokenClient))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nom").value("Salle Atlas"))
                .andExpect(jsonPath("$.equipements").value(hasItem("Micro")));
    }

    @Test
    void scenarioEchec_doublon_refuseAvecMessageEtAucuneNouvelleSalleNiEnListeNiEnReservation() throws Exception {
        String tokenGerant = connexion("gerant@calmaspace.com");
        ajouterSalle(tokenGerant, "{\"nom\":\"Salle Atlas\",\"type\":\"SALLE_DE_GROUPE\",\"capacite\":5}")
                .andExpect(status().isCreated());
        long avant = salleRepository.count();

        // Deuxième ajout du même nom (casse et espaces différents)
        ajouterSalle(tokenGerant, "{\"nom\":\" salle ATLAS \",\"type\":\"SALLE_DE_FORMATION\",\"capacite\":30}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Une salle porte déjà ce nom : salle ATLAS"));

        assertThat(salleRepository.count()).isEqualTo(avant);
        // Aucune salle de 30 places nommée Atlas n'est proposée à la réservation
        String tokenClient = connexion("client@calmaspace.com");
        rechercherPourReserver(tokenClient, 30)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.nom =~ /(?i).*atlas.*/)]").value(empty()));
    }

    @Test
    void scenarioEchec_capaciteInvalide_refuseAvecMessageSurLeChampEtRienNEstCree() throws Exception {
        String tokenGerant = connexion("gerant@calmaspace.com");
        long avant = salleRepository.count();

        ajouterSalle(tokenGerant, "{\"nom\":\"Salle Atlas\",\"type\":\"SALLE_DE_GROUPE\",\"capacite\":0}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.capacite")
                        .value("La capacité doit être un entier strictement positif"));

        assertThat(salleRepository.count()).isEqualTo(avant);
        mockMvc.perform(get("/api/salles").header("Authorization", "Bearer " + tokenGerant))
                .andExpect(jsonPath("$[*].nom").value(not(hasItem("Salle Atlas"))));
    }
}
