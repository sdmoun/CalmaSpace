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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests d'intégration US4.4 (T4.4.2, T4.4.4, T4.4.5, T4.4.6).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class OccupationSalleControllerTest {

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

    private User clientDemandeur;
    private User autreClient;
    private Salle salleActive;
    private Salle salleDesactivee;

    @BeforeEach
    void setUp() {
        clientDemandeur = creerClient("demandeur.occ@test.com", "Demandeur", "Jean");
        autreClient = creerClient("confidentiel.occ@test.com", "ConfidentielNom", "ConfidentielPrenom");

        salleActive = salleRepository.save(new Salle("Salle Occupation", TypeSalle.SALLE_DE_REUNION, 8, Set.of("Écran")));
        Salle inactive = new Salle("Salle Fermée", TypeSalle.BOX_INDIVIDUEL, 1, Set.of());
        inactive.setActive(false);
        salleDesactivee = salleRepository.save(inactive);
    }

    private User creerClient(String email, String nom, String prenom) {
        User user = new User();
        user.setEmail(email);
        user.setNom(nom);
        user.setPrenom(prenom);
        user.setTelephone("0600000000");
        user.setProfilType("Standard");
        user.setPassword(passwordEncoder.encode("Password123!"));
        user.setRole(Role.CLIENT);
        return userRepository.save(user);
    }

    private String tokenPour(User user) {
        return jwtService.generateToken(user.getEmail(), Map.of("role", user.getRole().name()));
    }

    @Test
    void getOccupation_retourneCreneauxEtMasqueNomsDesAutresClients() throws Exception {
        LocalDate date = LocalDate.now().plusDays(2);
        reservationRepository.save(new Reservation(
                salleActive, autreClient, date, LocalTime.of(10, 0), LocalTime.of(12, 0),
                3, StatutReservation.CONFIRMEE, NatureReservation.REUNION, false));
        // Une réservation annulée ne doit pas bloquer le créneau
        reservationRepository.save(new Reservation(
                salleActive, autreClient, date, LocalTime.of(14, 0), LocalTime.of(15, 0),
                2, StatutReservation.ANNULEE, NatureReservation.REUNION, false));

        String json = mockMvc.perform(get("/api/salles/" + salleActive.getId() + "/occupation")
                        .param("date", date.toString())
                        .header("Authorization", "Bearer " + tokenPour(clientDemandeur)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.salleNom").value("Salle Occupation"))
                .andExpect(jsonPath("$.creneaux[0].statut").value("INDISPONIBLE_HORS_OUVERTURE"))
                .andExpect(jsonPath("$.creneaux[1].statut").value("LIBRE"))
                .andExpect(jsonPath("$.creneaux[2].statut").value("OCCUPE"))
                .andExpect(jsonPath("$.creneaux[3].statut").value("LIBRE"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        // T4.4.5 : aucune information personnelle d'un autre client ne doit apparaître
        assertThat(json).doesNotContain("ConfidentielNom");
        assertThat(json).doesNotContain("ConfidentielPrenom");
        assertThat(json).doesNotContain("confidentiel.occ@test.com");
    }

    @Test
    void getOccupation_refuseSalleDesactiveeEtAccesNonAuthentifie() throws Exception {
        LocalDate date = LocalDate.now().plusDays(2);

        mockMvc.perform(get("/api/salles/" + salleActive.getId() + "/occupation")
                        .param("date", date.toString()))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/salles/" + salleDesactivee.getId() + "/occupation")
                        .param("date", date.toString())
                        .header("Authorization", "Bearer " + tokenPour(clientDemandeur)))
                .andExpect(status().isNotFound());
    }
}
