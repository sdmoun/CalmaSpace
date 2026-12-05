package com.calmaspace.gestionsalles.controller;

import com.calmaspace.gestionsalles.model.NatureReservation;
import com.calmaspace.gestionsalles.model.Reservation;
import com.calmaspace.gestionsalles.model.Role;
import com.calmaspace.gestionsalles.model.Salle;
import com.calmaspace.gestionsalles.model.StatutReservation;
import com.calmaspace.gestionsalles.model.TypeSalle;
import com.calmaspace.gestionsalles.model.User;
import com.calmaspace.gestionsalles.repository.ReservationRepository;
import com.calmaspace.gestionsalles.repository.SalleRepository;
import com.calmaspace.gestionsalles.repository.UserRepository;
import com.calmaspace.gestionsalles.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Map;
import java.util.Set;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * US7.1 : planning du jour de l'agent de suivi.
 * CA1 : salle, créneau, client, nombre de personnes.
 * CA2 : trié par heure de début.
 * CA4 : message si aucune réservation (vérifié côté frontend, la liste vide suffit ici).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SuiviControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SalleRepository salleRepository;

    @Autowired
    private ReservationRepository reservationRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private User client;
    private User agentSuivi;
    private User agentPaiement;
    private User gerant;
    private Salle salleAlpha;
    private Salle salleZenith;

    @BeforeEach
    void setUp() {
        client = creerUtilisateur("client.suivi@test.com", Role.CLIENT);
        agentSuivi = creerUtilisateur("suivi.suivi@test.com", Role.AGENT_SUIVI);
        agentPaiement = creerUtilisateur("paiement.suivi@test.com", Role.AGENT_PAIEMENT);
        gerant = creerUtilisateur("gerant.suivi@test.com", Role.GERANT);

        salleAlpha = salleRepository.save(new Salle("Salle Alpha US7", TypeSalle.SALLE_DE_REUNION, 8, Set.of()));
        salleZenith = salleRepository.save(new Salle("Salle Zenith US7", TypeSalle.SALLE_DE_REUNION, 8, Set.of()));
    }

    @Test
    void planning_affichePourChaqueReservation_salleCreneauClientEtNombreDePersonnes() throws Exception {
        LocalDate aujourdhui = LocalDate.now();
        reservationRepository.save(new Reservation(salleAlpha, client, aujourdhui,
                LocalTime.of(9, 0), LocalTime.of(10, 0), 3, StatutReservation.CONFIRMEE,
                NatureReservation.REUNION, false));

        mockMvc.perform(get("/api/suivi/reservations").header("Authorization", bearer(agentSuivi)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].salleNom").value("Salle Alpha US7"))
                .andExpect(jsonPath("$[0].heureDebut").value("09:00:00"))
                .andExpect(jsonPath("$[0].heureFin").value("10:00:00"))
                .andExpect(jsonPath("$[0].client").exists())
                .andExpect(jsonPath("$[0].nombrePersonnes").value(3));
    }

    @Test
    void planning_neRenvoieQueLesReservationsDAujourdhui_pasHierNiDemain() throws Exception {
        LocalDate aujourdhui = LocalDate.now();
        reservationRepository.save(new Reservation(salleAlpha, client, aujourdhui.minusDays(1),
                LocalTime.of(9, 0), LocalTime.of(10, 0), 1, StatutReservation.CONFIRMEE,
                NatureReservation.REVISION_PERSONNELLE, false));
        reservationRepository.save(new Reservation(salleAlpha, client, aujourdhui,
                LocalTime.of(9, 0), LocalTime.of(10, 0), 1, StatutReservation.CONFIRMEE,
                NatureReservation.REVISION_PERSONNELLE, false));
        reservationRepository.save(new Reservation(salleAlpha, client, aujourdhui.plusDays(1),
                LocalTime.of(9, 0), LocalTime.of(10, 0), 1, StatutReservation.CONFIRMEE,
                NatureReservation.REVISION_PERSONNELLE, false));

        mockMvc.perform(get("/api/suivi/reservations").header("Authorization", bearer(agentSuivi)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].date", org.hamcrest.Matchers.everyItem(
                        org.hamcrest.Matchers.is(aujourdhui.toString()))));
    }

    @Test
    void planning_excluLesReservationsAnnulees() throws Exception {
        LocalDate aujourdhui = LocalDate.now();
        Reservation annulee = reservationRepository.save(new Reservation(salleAlpha, client, aujourdhui,
                LocalTime.of(9, 0), LocalTime.of(10, 0), 1, StatutReservation.CONFIRMEE,
                NatureReservation.REVISION_PERSONNELLE, false));
        annulee.setStatut(StatutReservation.ANNULEE);
        reservationRepository.save(annulee);

        mockMvc.perform(get("/api/suivi/reservations").header("Authorization", bearer(agentSuivi)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$", org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.hasItem(
                                org.hamcrest.Matchers.hasEntry("id", annulee.getId().intValue())))));
    }

    @Test
    void planning_estTrieParHeureDeDebut_memeSiLordreAlphabetiqueDesSallesDiffere() throws Exception {
        // CA2 : tri par heure de début, pas par salle. Zenith (9h) doit donc précéder Alpha (10h).
        LocalDate aujourdhui = LocalDate.now();
        reservationRepository.save(new Reservation(salleAlpha, client, aujourdhui,
                LocalTime.of(10, 0), LocalTime.of(11, 0), 1, StatutReservation.CONFIRMEE,
                NatureReservation.REUNION, false));
        reservationRepository.save(new Reservation(salleZenith, client, aujourdhui,
                LocalTime.of(9, 0), LocalTime.of(9, 30), 1, StatutReservation.CONFIRMEE,
                NatureReservation.REUNION, false));

        mockMvc.perform(get("/api/suivi/reservations").header("Authorization", bearer(agentSuivi)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].salleNom").value("Salle Zenith US7"))
                .andExpect(jsonPath("$[0].heureDebut").value("09:00:00"))
                .andExpect(jsonPath("$[1].salleNom").value("Salle Alpha US7"))
                .andExpect(jsonPath("$[1].heureDebut").value("10:00:00"));
    }

    @Test
    void planning_estAccessibleAuGerant() throws Exception {
        mockMvc.perform(get("/api/suivi/reservations").header("Authorization", bearer(gerant)))
                .andExpect(status().isOk());
    }

    @Test
    void planning_estInterditAuClientEtAlAgentDePaiement() throws Exception {
        mockMvc.perform(get("/api/suivi/reservations").header("Authorization", bearer(client)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/suivi/reservations").header("Authorization", bearer(agentPaiement)))
                .andExpect(status().isForbidden());
    }

    @Test
    void planning_sansReservationCeJourLa_renvoieUneListeVide() throws Exception {
        // Jour lointain, sans aucune réservation créée par ce test ni par le DataSeeder
        LocalDate jourSansReservation = LocalDate.now().plusDays(180);

        mockMvc.perform(get("/api/suivi/reservations")
                        .param("date", jourSansReservation.toString())
                        .header("Authorization", bearer(agentSuivi)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$", org.hamcrest.Matchers.empty()));
    }

    private String bearer(User user) {
        return "Bearer " + jwtService.generateToken(user.getEmail(), Map.of("role", user.getRole().name()));
    }

    private User creerUtilisateur(String email, Role role) {
        User user = new User();
        user.setEmail(email);
        user.setNom("Test");
        user.setPrenom("US71");
        user.setTelephone("0600000000");
        user.setProfilType("Standard");
        user.setPassword(passwordEncoder.encode("Password123!"));
        user.setRole(role);
        return userRepository.save(user);
    }
}
