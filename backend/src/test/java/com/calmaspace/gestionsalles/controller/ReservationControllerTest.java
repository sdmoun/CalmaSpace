package com.calmaspace.gestionsalles.controller;

import com.calmaspace.gestionsalles.model.NatureReservation;
import com.calmaspace.gestionsalles.model.Parametres;
import com.calmaspace.gestionsalles.model.Reservation;
import com.calmaspace.gestionsalles.model.Role;
import com.calmaspace.gestionsalles.model.Salle;
import com.calmaspace.gestionsalles.model.StatutReservation;
import com.calmaspace.gestionsalles.model.TarifSalle;
import com.calmaspace.gestionsalles.model.TypeSalle;
import com.calmaspace.gestionsalles.model.User;
import com.calmaspace.gestionsalles.repository.ParametresRepository;
import com.calmaspace.gestionsalles.repository.ReservationRepository;
import com.calmaspace.gestionsalles.repository.SalleRepository;
import com.calmaspace.gestionsalles.repository.TarifSalleRepository;
import com.calmaspace.gestionsalles.repository.UserRepository;
import com.calmaspace.gestionsalles.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests d'intégration US5.6 (GET /api/reservations/me) :
 * séparation à venir / passées, tri, isolation entre clients, liste vide et sécurité.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ReservationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SalleRepository salleRepository;

    @Autowired
    private ReservationRepository reservationRepository;

    @Autowired
    private TarifSalleRepository tarifSalleRepository;

    @Autowired
    private ParametresRepository parametresRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private User clientA;
    private User clientB;
    private User agentSuivi;
    private User gerant;
    private Salle salleA;
    private Salle salleB;

    @BeforeEach
    void setUp() {
        clientA = creerUtilisateur("clientA.res@test.com", "Client", "Alice", Role.CLIENT);
        clientB = creerUtilisateur("clientB.res@test.com", "Client", "Bob", Role.CLIENT);
        agentSuivi = creerUtilisateur("suivi.res@test.com", "Suivi", "Lea", Role.AGENT_SUIVI);
        gerant = creerUtilisateur("gerant.res@test.com", "Gerant", "Amna", Role.GERANT);

        salleA = salleRepository.save(new Salle("Salle Test A", TypeSalle.SALLE_DE_REUNION, 8, Set.of("Écran")));
        salleB = salleRepository.save(new Salle("Box Test B", TypeSalle.BOX_INDIVIDUEL, 1, Set.of("Wi-Fi")));
    }

    private User creerUtilisateur(String email, String nom, String prenom, Role role) {
        User user = new User();
        user.setEmail(email);
        user.setNom(nom);
        user.setPrenom(prenom);
        user.setTelephone("0600000000");
        user.setProfilType("Standard");
        user.setPassword(passwordEncoder.encode("Password123!"));
        user.setRole(role);
        return userRepository.save(user);
    }

    private String tokenPour(User user) {
        return jwtService.generateToken(user.getEmail(), Map.of("role", user.getRole().name()));
    }

    @Test
    void getMesReservations_retourneUniquementReservationsDuClientTriees() throws Exception {
        reservationRepository.save(new Reservation(
                salleA, clientA, LocalDate.now().plusDays(5), LocalTime.of(14, 0), LocalTime.of(16, 0),
                4, StatutReservation.CONFIRMEE, NatureReservation.REUNION, false));
        reservationRepository.save(new Reservation(
                salleB, clientA, LocalDate.now().plusDays(1), LocalTime.of(9, 0), LocalTime.of(11, 0),
                1, StatutReservation.CONFIRMEE, NatureReservation.REVISION_PERSONNELLE, true));
        reservationRepository.save(new Reservation(
                salleA, clientA, LocalDate.now().minusDays(1), LocalTime.of(10, 0), LocalTime.of(12, 0),
                3, StatutReservation.CONFIRMEE, NatureReservation.FORMATION_GROUPE, true));
        reservationRepository.save(new Reservation(
                salleB, clientA, LocalDate.now().minusDays(4), LocalTime.of(14, 0), LocalTime.of(15, 0),
                1, StatutReservation.CONFIRMEE, NatureReservation.TACHE_PERSONNELLE, false));

        // Réservation d'un autre client : ne doit jamais apparaître dans la réponse de clientA
        reservationRepository.save(new Reservation(
                salleA, clientB, LocalDate.now().plusDays(2), LocalTime.of(10, 0), LocalTime.of(12, 0),
                2, StatutReservation.CONFIRMEE, NatureReservation.REUNION, true));

        mockMvc.perform(get("/api/reservations/me")
                        .header("Authorization", "Bearer " + tokenPour(clientA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aVenir", hasSize(2)))
                .andExpect(jsonPath("$.aVenir[0].salleNom").value("Box Test B"))
                .andExpect(jsonPath("$.aVenir[0].typeSalle").value("Box individuel"))
                .andExpect(jsonPath("$.aVenir[0].libelleNature").value("Révision personnelle"))
                .andExpect(jsonPath("$.aVenir[0].payee").value(true))
                .andExpect(jsonPath("$.aVenir[1].salleNom").value("Salle Test A"))
                .andExpect(jsonPath("$.aVenir[1].typeSalle").value("Salle de réunion"))
                .andExpect(jsonPath("$.aVenir[1].payee").value(false))
                .andExpect(jsonPath("$.passees", hasSize(2)))
                .andExpect(jsonPath("$.passees[0].libelleNature").value("Formation de groupe"))
                .andExpect(jsonPath("$.passees[1].libelleNature").value("Tâche personnelle"));
    }

    @Test
    void getMesReservations_retourneListesVidesSiAucuneReservation() throws Exception {
        mockMvc.perform(get("/api/reservations/me")
                        .header("Authorization", "Bearer " + tokenPour(clientB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aVenir", hasSize(0)))
                .andExpect(jsonPath("$.passees", hasSize(0)));
    }

    @Test
    void getMesReservations_refuseAccesSansAuthentification() throws Exception {
        mockMvc.perform(get("/api/reservations/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getMesReservations_refuseAccesPourRoleNonClient() throws Exception {
        mockMvc.perform(get("/api/reservations/me")
                        .header("Authorization", "Bearer " + tokenPour(gerant)))
                .andExpect(status().isForbidden());
    }

    @Test
    void creerReservationClient_accepteDureeEgaleAMaxEtRefuseSiDepassementOuFinInvalide() throws Exception {
        String dateFuture = LocalDate.now().plusDays(3).toString();

        // Durée == max (2 h) -> acceptée (CA2)
        String bodyExactMax = """
                {"salleId":%d,"date":"%s","heureDebut":"09:00","heureFin":"11:00","nombrePersonnes":2,"nature":"REUNION"}
                """.formatted(salleA.getId(), dateFuture);

        mockMvc.perform(post("/api/reservations")
                        .header("Authorization", "Bearer " + tokenPour(clientA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyExactMax))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.salleNom").value("Salle Test A"));

        // Durée > max (2 h 01) -> refusée avec la limite dans le message (CA1)
        String bodyTropLong = """
                {"salleId":%d,"date":"%s","heureDebut":"09:00","heureFin":"11:01","nombrePersonnes":2,"nature":"REUNION"}
                """.formatted(salleA.getId(), dateFuture);

        mockMvc.perform(post("/api/reservations")
                        .header("Authorization", "Bearer " + tokenPour(clientA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyTropLong))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("2 h")));

        // Fin <= début -> refusée (CA4)
        String bodyFinInvalide = """
                {"salleId":%d,"date":"%s","heureDebut":"14:00","heureFin":"14:00","nombrePersonnes":1,"nature":"REUNION"}
                """.formatted(salleA.getId(), dateFuture);

        mockMvc.perform(post("/api/reservations")
                        .header("Authorization", "Bearer " + tokenPour(clientA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyFinInvalide))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("postérieure")));
    }

    @Test
    void modifierReservationClient_controleAussiLaDureeMaximale() throws Exception {
        Reservation existante = reservationRepository.save(new Reservation(
                salleA, clientA, LocalDate.now().plusDays(2), LocalTime.of(10, 0), LocalTime.of(11, 0),
                2, StatutReservation.CONFIRMEE, NatureReservation.REUNION, false));

        String bodyDepassement = """
                {"salleId":%d,"date":"%s","heureDebut":"10:00","heureFin":"13:30","nombrePersonnes":2,"nature":"REUNION"}
                """.formatted(salleA.getId(), LocalDate.now().plusDays(2));

        mockMvc.perform(put("/api/reservations/" + existante.getId())
                        .header("Authorization", "Bearer " + tokenPour(clientA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyDepassement))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("2 h")));
    }

    @Test
    void suiviReservations_appliqueMemeControleDureePourAgentDeSuivi() throws Exception {
        String dateFuture = LocalDate.now().plusDays(4).toString();

        // Création par agent de suivi dépassant 2 h -> refusée (CA3)
        String bodyTropLong = """
                {"clientEmail":"clientA.res@test.com","salleId":%d,"date":"%s","heureDebut":"08:00","heureFin":"11:00","nombrePersonnes":2,"nature":"REUNION"}
                """.formatted(salleA.getId(), dateFuture);

        mockMvc.perform(post("/api/suivi/reservations")
                        .header("Authorization", "Bearer " + tokenPour(agentSuivi))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyTropLong))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("2 h")));

        // Création valide par agent de suivi (durée == 2 h) -> acceptée
        String bodyValide = """
                {"clientEmail":"clientA.res@test.com","salleId":%d,"date":"%s","heureDebut":"08:00","heureFin":"10:00","nombrePersonnes":2,"nature":"REUNION"}
                """.formatted(salleA.getId(), dateFuture);

        mockMvc.perform(post("/api/suivi/reservations")
                        .header("Authorization", "Bearer " + tokenPour(agentSuivi))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyValide))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.salleNom").value("Salle Test A"));
    }

    @Test
    void suiviReservations_combineFiltresSalleEtPaiementEtPeutLesReinitialiser() throws Exception {
        LocalDate date = LocalDate.now().plusDays(3);
        reservationRepository.save(new Reservation(
                salleA, clientA, date, LocalTime.of(9, 0), LocalTime.of(10, 0),
                2, StatutReservation.CONFIRMEE));
        reservationRepository.save(new Reservation(
                salleB, clientA, date, LocalTime.of(10, 0), LocalTime.of(11, 0),
                1, StatutReservation.CONFIRMEE));
        reservationRepository.save(new Reservation(
                salleA, clientB, date, LocalTime.of(11, 0), LocalTime.of(12, 0),
                2, StatutReservation.CONFIRMEE, NatureReservation.REUNION, true));

        mockMvc.perform(get("/api/suivi/reservations")
                        .header("Authorization", "Bearer " + tokenPour(agentSuivi))
                        .param("date", date.toString())
                        .param("salleId", salleA.getId().toString())
                        .param("payee", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].salleId").value(salleA.getId()))
                .andExpect(jsonPath("$[0].payee").value(false));

        mockMvc.perform(get("/api/suivi/reservations")
                        .header("Authorization", "Bearer " + tokenPour(agentSuivi))
                        .param("date", date.toString())
                        .param("salleId", salleA.getId().toString())
                        .param("payee", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].payee").value(true));

        mockMvc.perform(get("/api/suivi/reservations")
                        .header("Authorization", "Bearer " + tokenPour(agentSuivi))
                        .param("date", date.toString())
                        .param("salleId", salleB.getId().toString())
                        .param("payee", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // Réinitialiser les filtres renvoie toutes les réservations non annulées de la date.
        mockMvc.perform(get("/api/suivi/reservations")
                        .header("Authorization", "Bearer " + tokenPour(agentSuivi))
                        .param("date", date.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)));

        // toutes=true renvoie les réservations de tous les clients quelle que soit la date
        mockMvc.perform(get("/api/suivi/reservations")
                        .header("Authorization", "Bearer " + tokenPour(agentSuivi))
                        .param("toutes", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(org.hamcrest.Matchers.greaterThanOrEqualTo(3))));
    }

    @Test
    void creerReservationClient_refuseSansNature() throws Exception {
        String dateFuture = LocalDate.now().plusDays(5).toString();
        String bodySansNature = """
                {"salleId":%d,"date":"%s","heureDebut":"09:00","heureFin":"11:00","nombrePersonnes":2}
                """.formatted(salleA.getId(), dateFuture);

        mockMvc.perform(post("/api/reservations")
                        .header("Authorization", "Bearer " + tokenPour(clientA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodySansNature))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.nature").exists());
    }

    @Test
    void creerReservationClient_rendCreneauIndisponibleEtRetournePrix() throws Exception {
        tarifSalleRepository.findByTypeSalle(TypeSalle.SALLE_DE_REUNION)
                .orElseGet(() -> tarifSalleRepository.save(
                        new TarifSalle(TypeSalle.SALLE_DE_REUNION, new BigDecimal("25.000"), new BigDecimal("150.000"))
                ));

        String dateFuture = LocalDate.now().plusDays(6).toString();
        String body = """
                {"salleId":%d,"date":"%s","heureDebut":"10:00","heureFin":"12:00","nombrePersonnes":2,"nature":"REUNION"}
                """.formatted(salleA.getId(), dateFuture);

        mockMvc.perform(post("/api/reservations")
                        .header("Authorization", "Bearer " + tokenPour(clientA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.salleNom").value("Salle Test A"))
                .andExpect(jsonPath("$.libelleNature").value("Réunion"))
                .andExpect(jsonPath("$.prix").isNumber());

        // Un autre client ne peut pas réserver le même créneau (CA3)
        mockMvc.perform(post("/api/reservations")
                        .header("Authorization", "Bearer " + tokenPour(clientB))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict());
    }

    @Test
    void modifierReservationClient_decalageDe10MinSurSaPropreReservation_estAcceptee() throws Exception {
        // La réservation ne doit pas être considérée en conflit avec elle-même (US5.3).
        Reservation existante = reservationRepository.save(new Reservation(
                salleA, clientA, LocalDate.now().plusDays(12), LocalTime.of(10, 0), LocalTime.of(11, 0),
                2, StatutReservation.CONFIRMEE, NatureReservation.REUNION, false));

        String bodyDecale = """
                {"salleId":%d,"date":"%s","heureDebut":"10:10","heureFin":"11:10","nombrePersonnes":2,"nature":"REUNION"}
                """.formatted(salleA.getId(), LocalDate.now().plusDays(12));

        mockMvc.perform(put("/api/reservations/" + existante.getId())
                        .header("Authorization", "Bearer " + tokenPour(clientA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyDecale))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.heureDebut").value("10:10:00"))
                .andExpect(jsonPath("$.heureFin").value("11:10:00"));
    }

    @Test
    void getError_sansAuthentification_nestPasRejeteCommeNonAuthentifie() throws Exception {
        // Defense en profondeur (US5.3) : si un bug cause un 500 non intercepte, Spring Boot
        // redirige en interne vers /error. Si cette route n'est pas permitAll, la chaine de
        // securite la rejette comme non authentifiee (401 "Non authentifie"), ce qui deconnecte
        // a tort le client a la place de laisser remonter la vraie erreur 500.
        mockMvc.perform(get("/error"))
                .andExpect(result -> assertThat(result.getResponse().getStatus()).isNotEqualTo(401));
    }

    // ----- US5.3 : chevauchement et temps de battement -----

    @Test
    void creerReservationClient_refuseSiCreneauDansLeBattementEtMessageExplicite() throws Exception {
        LocalDate dateFuture = LocalDate.now().plusDays(7);
        reservationRepository.save(new Reservation(
                salleA, clientA, dateFuture, LocalTime.of(10, 0), LocalTime.of(12, 0),
                4, StatutReservation.CONFIRMEE, NatureReservation.REUNION, false));

        // Commence 5 min après la fin de l'existante : à l'intérieur du battement de 15 min (CA1/CA2)
        String bodyDansLeBattement = """
                {"salleId":%d,"date":"%s","heureDebut":"12:05","heureFin":"13:00","nombrePersonnes":2,"nature":"REUNION"}
                """.formatted(salleA.getId(), dateFuture);

        mockMvc.perform(post("/api/reservations")
                        .header("Authorization", "Bearer " + tokenPour(clientB))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyDansLeBattement))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error", containsString("Salle Test A")))
                .andExpect(jsonPath("$.error", containsString("10:00")))
                .andExpect(jsonPath("$.error", containsString("12:00")))
                .andExpect(jsonPath("$.error", containsString("12:15")))
                .andExpect(jsonPath("$.error", not(containsString("Alice"))))
                .andExpect(jsonPath("$.error", not(containsString("clientA"))));

        // Rien n'a été enregistré en plus de la réservation existante sur cette salle et ce jour
        long nombreReservationsSalleAJourTeste = reservationRepository.findAll().stream()
                .filter(r -> r.getSalle().getId().equals(salleA.getId()) && r.getDate().equals(dateFuture))
                .count();
        assertThat(nombreReservationsSalleAJourTeste).isEqualTo(1);
    }

    @Test
    void creerReservationClient_accepteCreneauQuiCommenceExactementALaFinDuBattement() throws Exception {
        LocalDate dateFuture = LocalDate.now().plusDays(8);
        reservationRepository.save(new Reservation(
                salleA, clientA, dateFuture, LocalTime.of(10, 0), LocalTime.of(12, 0),
                4, StatutReservation.CONFIRMEE, NatureReservation.REUNION, false));

        // Commence exactement à la fin du battement (12:00 + 15 min) -> acceptée (CA4)
        String bodyApresBattement = """
                {"salleId":%d,"date":"%s","heureDebut":"12:15","heureFin":"13:00","nombrePersonnes":2,"nature":"REUNION"}
                """.formatted(salleA.getId(), dateFuture);

        mockMvc.perform(post("/api/reservations")
                        .header("Authorization", "Bearer " + tokenPour(clientB))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyApresBattement))
                .andExpect(status().isCreated());
    }

    @Test
    void creerReservationClient_memeCreneauSurAutreSalle_estAcceptee() throws Exception {
        LocalDate dateFuture = LocalDate.now().plusDays(9);
        reservationRepository.save(new Reservation(
                salleA, clientA, dateFuture, LocalTime.of(10, 0), LocalTime.of(12, 0),
                4, StatutReservation.CONFIRMEE, NatureReservation.REUNION, false));

        String body = """
                {"salleId":%d,"date":"%s","heureDebut":"10:00","heureFin":"12:00","nombrePersonnes":1,"nature":"REVISION_PERSONNELLE"}
                """.formatted(salleB.getId(), dateFuture);

        mockMvc.perform(post("/api/reservations")
                        .header("Authorization", "Bearer " + tokenPour(clientB))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());
    }

    @Test
    void creerReservationClient_memeCreneauUnAutreJour_estAcceptee() throws Exception {
        LocalDate jour1 = LocalDate.now().plusDays(10);
        LocalDate jour2 = jour1.plusDays(1);
        reservationRepository.save(new Reservation(
                salleA, clientA, jour1, LocalTime.of(10, 0), LocalTime.of(12, 0),
                4, StatutReservation.CONFIRMEE, NatureReservation.REUNION, false));

        String body = """
                {"salleId":%d,"date":"%s","heureDebut":"10:00","heureFin":"12:00","nombrePersonnes":1,"nature":"REUNION"}
                """.formatted(salleA.getId(), jour2);

        mockMvc.perform(post("/api/reservations")
                        .header("Authorization", "Bearer " + tokenPour(clientB))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());
    }

    @Test
    void creerReservationClient_refuseCreneauPresDeMinuitSansBouclerSurLeLendemain() throws Exception {
        // Existante 22:00-23:50, B=15 : sans le plafonnement de ReservationRules, la requête
        // BD élargie boucle vers 00:xx et ne détecte pas ce conflit pourtant réel (US5.3).
        // Horaires élargis (US5.1) pour que ce créneau tardif reste dans les heures d'ouverture :
        // ce test cible spécifiquement le bug de bouclage à minuit, pas les horaires.
        Parametres parametres = parametresRepository.findById(Parametres.ID_UNIQUE).orElseThrow();
        parametres.setHeureOuverture(LocalTime.of(0, 0));
        parametres.setHeureFermeture(LocalTime.of(23, 59, 59));
        parametresRepository.save(parametres);

        LocalDate dateFuture = LocalDate.now().plusDays(13);
        reservationRepository.save(new Reservation(
                salleA, clientA, dateFuture, LocalTime.of(22, 0), LocalTime.of(23, 50),
                4, StatutReservation.CONFIRMEE, NatureReservation.REUNION, false));

        String bodyPresDeMinuit = """
                {"salleId":%d,"date":"%s","heureDebut":"23:55","heureFin":"23:59","nombrePersonnes":2,"nature":"REUNION"}
                """.formatted(salleA.getId(), dateFuture);

        mockMvc.perform(post("/api/reservations")
                        .header("Authorization", "Bearer " + tokenPour(clientB))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyPresDeMinuit))
                .andExpect(status().isConflict());
    }

    @Test
    void creerReservationClient_memeCreneauQuUneReservationAnnulee_estAcceptee() throws Exception {
        LocalDate dateFuture = LocalDate.now().plusDays(11);
        reservationRepository.save(new Reservation(
                salleA, clientA, dateFuture, LocalTime.of(10, 0), LocalTime.of(12, 0),
                4, StatutReservation.ANNULEE, NatureReservation.REUNION, false));

        String body = """
                {"salleId":%d,"date":"%s","heureDebut":"10:00","heureFin":"12:00","nombrePersonnes":1,"nature":"REUNION"}
                """.formatted(salleA.getId(), dateFuture);

        mockMvc.perform(post("/api/reservations")
                        .header("Authorization", "Bearer " + tokenPour(clientB))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());
    }

    // ---------- Type de salle / type de réservation ----------

    @Test
    void creerReservationClient_formationDeGroupeDansUnBox_estRefuseeAvecLesTypesAcceptes() throws Exception {
        long avant = reservationRepository.count();
        String body = """
                {"salleId":%d,"date":"%s","heureDebut":"10:00","heureFin":"11:00","nombrePersonnes":1,"nature":"FORMATION_GROUPE"}
                """.formatted(salleB.getId(), LocalDate.now().plusDays(20));

        mockMvc.perform(post("/api/reservations")
                        .header("Authorization", "Bearer " + tokenPour(clientA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("« Formation de groupe »")))
                .andExpect(jsonPath("$.error", containsString("Box individuel")))
                .andExpect(jsonPath("$.error", containsString("« Salle de groupe » ou « Salle de formation »")));

        // Rien n'a été enregistré
        assertThat(reservationRepository.count()).isEqualTo(avant);
    }

    @Test
    void modifierReservationClient_versUnTypeIncompatibleAvecLaSalle_estRefusee() throws Exception {
        LocalDate date = LocalDate.now().plusDays(21);
        Reservation existante = reservationRepository.save(new Reservation(
                salleA, clientB, date, LocalTime.of(10, 0), LocalTime.of(11, 0),
                2, StatutReservation.CONFIRMEE, NatureReservation.REUNION, false));

        // Même salle de réunion, mais la nature devient « Révision personnelle » -> refusé
        String body = """
                {"salleId":%d,"date":"%s","heureDebut":"10:00","heureFin":"11:00","nombrePersonnes":1,"nature":"REVISION_PERSONNELLE"}
                """.formatted(salleA.getId(), date);

        mockMvc.perform(put("/api/reservations/" + existante.getId())
                        .header("Authorization", "Bearer " + tokenPour(clientB))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("« Révision personnelle »")));
    }

    @Test
    void agentDeSuivi_estSoumisALaRegleDuTypeDeSalle() throws Exception {
        String body = """
                {"clientEmail":"clientA.res@test.com","salleId":%d,"date":"%s","heureDebut":"10:00","heureFin":"11:00","nombrePersonnes":1,"nature":"REVISION_PERSONNELLE"}
                """.formatted(salleA.getId(), LocalDate.now().plusDays(22));

        mockMvc.perform(post("/api/suivi/reservations")
                        .header("Authorization", "Bearer " + tokenPour(agentSuivi))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("Salle de réunion")));
    }

    // ---------- US5.9 (GDS-448) : le client modifie sa réservation ----------

    /** Relit la réservation en base pour vérifier qu'un refus ne l'a pas modifiée (CA4). */
    private void verifierInchangee(Reservation avant) {
        Reservation enBase = reservationRepository.findById(avant.getId()).orElseThrow();
        assertThat(enBase.getDate()).isEqualTo(avant.getDate());
        assertThat(enBase.getHeureDebut()).isEqualTo(avant.getHeureDebut());
        assertThat(enBase.getHeureFin()).isEqualTo(avant.getHeureFin());
        assertThat(enBase.getNombrePersonnes()).isEqualTo(avant.getNombrePersonnes());
        assertThat(enBase.getClient().getId()).isEqualTo(avant.getClient().getId());
    }

    @Test
    void modifierReservationClient_reservationDUnAutreClient_estRefuseeEn403EtInchangee() throws Exception {
        // CA1 : clientA tente de modifier la réservation de clientB
        LocalDate date = LocalDate.now().plusDays(23);
        Reservation deB = reservationRepository.save(new Reservation(
                salleA, clientB, date, LocalTime.of(10, 0), LocalTime.of(11, 0),
                2, StatutReservation.CONFIRMEE, NatureReservation.REUNION, false));

        String body = """
                {"salleId":%d,"date":"%s","heureDebut":"14:00","heureFin":"15:00","nombrePersonnes":3,"nature":"REUNION"}
                """.formatted(salleA.getId(), date);

        mockMvc.perform(put("/api/reservations/" + deB.getId())
                        .header("Authorization", "Bearer " + tokenPour(clientA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden());

        verifierInchangee(deB); // CA4
    }

    @Test
    void modifierReservationClient_versUnCreneauDejaPrisParUneAutreReservation_estRefuseeEn409EtInchangee() throws Exception {
        // CA2 (chevauchement) : la réservation de clientA est déplacée sur celle de clientB
        LocalDate date = LocalDate.now().plusDays(24);
        reservationRepository.save(new Reservation(
                salleA, clientB, date, LocalTime.of(14, 0), LocalTime.of(16, 0),
                2, StatutReservation.CONFIRMEE, NatureReservation.REUNION, false));
        Reservation deA = reservationRepository.save(new Reservation(
                salleA, clientA, date, LocalTime.of(9, 0), LocalTime.of(10, 0),
                2, StatutReservation.CONFIRMEE, NatureReservation.REUNION, false));

        String body = """
                {"salleId":%d,"date":"%s","heureDebut":"15:00","heureFin":"16:00","nombrePersonnes":2,"nature":"REUNION"}
                """.formatted(salleA.getId(), date);

        mockMvc.perform(put("/api/reservations/" + deA.getId())
                        .header("Authorization", "Bearer " + tokenPour(clientA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error", containsString("déjà réservée")));

        verifierInchangee(deA); // CA4
    }

    @Test
    void modifierReservationClient_horsDesHorairesDOuverture_estRefuseeEtInchangee() throws Exception {
        // CA2 (horaires d'ouverture, US5.1) : par défaut le centre est ouvert de 08:00 à 22:00
        LocalDate date = LocalDate.now().plusDays(25);
        Reservation deA = reservationRepository.save(new Reservation(
                salleA, clientA, date, LocalTime.of(9, 0), LocalTime.of(10, 0),
                2, StatutReservation.CONFIRMEE, NatureReservation.REUNION, false));

        String body = """
                {"salleId":%d,"date":"%s","heureDebut":"21:30","heureFin":"22:30","nombrePersonnes":2,"nature":"REUNION"}
                """.formatted(salleA.getId(), date);

        mockMvc.perform(put("/api/reservations/" + deA.getId())
                        .header("Authorization", "Bearer " + tokenPour(clientA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("Hors des horaires d'ouverture")));

        verifierInchangee(deA); // CA4
    }

    @Test
    void modifierReservationClient_valide_estEnregistreeEnBase() throws Exception {
        // Cas nominal : date, créneau, participants et nature sont bien mis à jour en base
        LocalDate date = LocalDate.now().plusDays(26);
        Reservation deA = reservationRepository.save(new Reservation(
                salleA, clientA, date, LocalTime.of(9, 0), LocalTime.of(10, 0),
                2, StatutReservation.CONFIRMEE, NatureReservation.REUNION, false));

        String body = """
                {"salleId":%d,"date":"%s","heureDebut":"13:00","heureFin":"14:30","nombrePersonnes":5,"nature":"REUNION"}
                """.formatted(salleA.getId(), date.plusDays(1));

        mockMvc.perform(put("/api/reservations/" + deA.getId())
                        .header("Authorization", "Bearer " + tokenPour(clientA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombrePersonnes").value(5));

        Reservation enBase = reservationRepository.findById(deA.getId()).orElseThrow();
        assertThat(enBase.getDate()).isEqualTo(date.plusDays(1));
        assertThat(enBase.getHeureDebut()).isEqualTo(LocalTime.of(13, 0));
        assertThat(enBase.getHeureFin()).isEqualTo(LocalTime.of(14, 30));
        assertThat(enBase.getNombrePersonnes()).isEqualTo(5);
    }

    @Test
    void modifierReservationClient_dejaPayee_estRefuseeEtInchangee() throws Exception {
        // CA5 : une réservation payée n'est plus modifiable (dernier paramètre = payee)
        LocalDate date = LocalDate.now().plusDays(27);
        Reservation payee = reservationRepository.save(new Reservation(
                salleA, clientA, date, LocalTime.of(9, 0), LocalTime.of(10, 0),
                2, StatutReservation.CONFIRMEE, NatureReservation.REUNION, true));

        String body = """
                {"salleId":%d,"date":"%s","heureDebut":"13:00","heureFin":"14:00","nombrePersonnes":2,"nature":"REUNION"}
                """.formatted(salleA.getId(), date);

        mockMvc.perform(put("/api/reservations/" + payee.getId())
                        .header("Authorization", "Bearer " + tokenPour(clientA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("déjà payée")));

        verifierInchangee(payee);
    }

    @Test
    void modifierReservationClient_dejaPassee_estRefuseeEtInchangee() throws Exception {
        // CA5 : une réservation d'hier n'est plus modifiable, même vers une date future
        Reservation passee = reservationRepository.save(new Reservation(
                salleA, clientA, LocalDate.now().minusDays(1), LocalTime.of(9, 0), LocalTime.of(10, 0),
                2, StatutReservation.CONFIRMEE, NatureReservation.REUNION, false));

        String body = """
                {"salleId":%d,"date":"%s","heureDebut":"13:00","heureFin":"14:00","nombrePersonnes":2,"nature":"REUNION"}
                """.formatted(salleA.getId(), LocalDate.now().plusDays(28));

        mockMvc.perform(put("/api/reservations/" + passee.getId())
                        .header("Authorization", "Bearer " + tokenPour(clientA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("passée")));

        verifierInchangee(passee);
    }

    // ---------- US5.10 (GDS-449) : l'agent de suivi modifie la réservation d'un client ----------

    private Reservation reservationDeA(LocalDate date) {
        return reservationRepository.save(new Reservation(
                salleA, clientA, date, LocalTime.of(9, 0), LocalTime.of(10, 0),
                2, StatutReservation.CONFIRMEE, NatureReservation.REUNION, false));
    }

    private ResultActions agentModifie(
            User qui, Reservation reservation, String heureDebut, String heureFin, int personnes, String nature)
            throws Exception {
        String body = """
                {"clientEmail":"clientA.res@test.com","salleId":%d,"date":"%s","heureDebut":"%s","heureFin":"%s","nombrePersonnes":%d,"nature":"%s"}
                """.formatted(salleA.getId(), reservation.getDate(), heureDebut, heureFin, personnes, nature);
        return mockMvc.perform(put("/api/suivi/reservations/" + reservation.getId())
                .header("Authorization", "Bearer " + tokenPour(qui))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    @Test
    void agentDeSuivi_modifieLaReservationDUnClient_estEnregistreeEnBase() throws Exception {
        // CA1 : l'agent de suivi peut modifier ; cas nominal enregistré en base
        Reservation deA = reservationDeA(LocalDate.now().plusDays(30));

        agentModifie(agentSuivi, deA, "13:00", "14:30", 4, "REUNION")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.heureDebut").value("13:00:00"))
                .andExpect(jsonPath("$.nombrePersonnes").value(4));

        Reservation enBase = reservationRepository.findById(deA.getId()).orElseThrow();
        assertThat(enBase.getHeureDebut()).isEqualTo(LocalTime.of(13, 0));
        assertThat(enBase.getHeureFin()).isEqualTo(LocalTime.of(14, 30));
        assertThat(enBase.getNombrePersonnes()).isEqualTo(4);
        assertThat(enBase.getClient().getId()).isEqualTo(clientA.getId());
    }

    @Test
    void gerant_peutAussiModifierLaReservationDUnClient() throws Exception {
        // CA1 : le gérant a aussi accès
        Reservation deA = reservationDeA(LocalDate.now().plusDays(31));

        agentModifie(gerant, deA, "11:00", "12:00", 2, "REUNION")
                .andExpect(status().isOk());
    }

    @Test
    void client_nePeutPasUtiliserLaModificationAgent_403EtInchangee() throws Exception {
        // CA1 : un client (même propriétaire) ne passe pas par la route de l'agent
        Reservation deA = reservationDeA(LocalDate.now().plusDays(32));

        agentModifie(clientA, deA, "11:00", "12:00", 2, "REUNION")
                .andExpect(status().isForbidden());

        verifierInchangee(deA); // CA3
    }

    @Test
    void agentDeSuivi_modificationQuiChevaucheUneAutreReservation_409EtInchangee() throws Exception {
        // CA2 (chevauchement + battement) et CA3
        Reservation deA = reservationDeA(LocalDate.now().plusDays(33));
        reservationRepository.save(new Reservation(
                salleA, clientB, deA.getDate(), LocalTime.of(14, 0), LocalTime.of(16, 0),
                2, StatutReservation.CONFIRMEE, NatureReservation.REUNION, false));

        agentModifie(agentSuivi, deA, "15:00", "16:00", 2, "REUNION")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error", containsString("déjà réservée")));

        verifierInchangee(deA);
    }

    @Test
    void agentDeSuivi_modificationHorsHorairesDOuverture_400EtInchangee() throws Exception {
        // CA2 (horaires d'ouverture 08:00-22:00 par défaut) et CA3
        Reservation deA = reservationDeA(LocalDate.now().plusDays(34));

        agentModifie(agentSuivi, deA, "07:00", "08:30", 2, "REUNION")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("Hors des horaires d'ouverture")));

        verifierInchangee(deA);
    }

    @Test
    void agentDeSuivi_modificationDepassantLaDureeMax_400EtInchangee() throws Exception {
        // CA2 (durée max 2 h par défaut) et CA3
        Reservation deA = reservationDeA(LocalDate.now().plusDays(35));

        agentModifie(agentSuivi, deA, "09:00", "11:30", 2, "REUNION")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("2 h")));

        verifierInchangee(deA);
    }

    @Test
    void agentDeSuivi_modificationDepassantLaCapacite_400EtInchangee() throws Exception {
        // CA2 (capacité : salleA = 8 places) et CA3
        Reservation deA = reservationDeA(LocalDate.now().plusDays(36));

        agentModifie(agentSuivi, deA, "09:00", "10:00", 9, "REUNION")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("8 personnes maximum")));

        verifierInchangee(deA);
    }

    @Test
    void agentDeSuivi_modificationAvecTypeIncompatibleAvecLaSalle_400EtInchangee() throws Exception {
        // CA2 (type de salle : pas de formation de groupe dans une salle de réunion) et CA3
        Reservation deA = reservationDeA(LocalDate.now().plusDays(37));

        agentModifie(agentSuivi, deA, "09:00", "10:00", 2, "FORMATION_GROUPE")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("« Formation de groupe »")));

        verifierInchangee(deA);
    }

    // ---------- Saisie par l'agent : email du client erroné ----------

    private ResultActions agentCree(String clientEmail) throws Exception {
        String body = """
                {"clientEmail":"%s","salleId":%d,"date":"%s","heureDebut":"09:00","heureFin":"10:00","nombrePersonnes":2,"nature":"REUNION"}
                """.formatted(clientEmail, salleA.getId(), LocalDate.now().plusDays(40));
        return mockMvc.perform(post("/api/suivi/reservations")
                .header("Authorization", "Bearer " + tokenPour(agentSuivi))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    @Test
    void agentDeSuivi_emailClientInconnu_400EtPas401() throws Exception {
        // Un 401 déconnectait l'agent (renvoi à la page de connexion) : c'est une simple erreur de saisie
        agentCree("personne@inconnu.com")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("Aucun client ne correspond à l'email « personne@inconnu.com »")));
    }

    @Test
    void agentDeSuivi_emailDUnCompteNonClient_400() throws Exception {
        agentCree(agentSuivi.getEmail())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("n'est pas un compte client")));
    }

    @Test
    void agentDeSuivi_modificationAvecEmailInconnu_400EtInchangee() throws Exception {
        Reservation deA = reservationDeA(LocalDate.now().plusDays(41));
        String body = """
                {"clientEmail":"personne@inconnu.com","salleId":%d,"date":"%s","heureDebut":"11:00","heureFin":"12:00","nombrePersonnes":2,"nature":"REUNION"}
                """.formatted(salleA.getId(), deA.getDate());

        mockMvc.perform(put("/api/suivi/reservations/" + deA.getId())
                        .header("Authorization", "Bearer " + tokenPour(agentSuivi))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());

        verifierInchangee(deA);
    }

    // ---------- US5.10 : l'agent ne modifie ni une réservation payée, ni une réservation passée ----------

    @Test
    void agentDeSuivi_reservationDejaPayee_400EtInchangee() throws Exception {
        Reservation payee = reservationRepository.save(new Reservation(
                salleA, clientA, LocalDate.now().plusDays(42), LocalTime.of(9, 0), LocalTime.of(10, 0),
                2, StatutReservation.CONFIRMEE, NatureReservation.REUNION, true));

        agentModifie(agentSuivi, payee, "11:00", "12:00", 2, "REUNION")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Cette réservation est déjà payée : elle ne peut plus être modifiée."));

        verifierInchangee(payee);
    }

    @Test
    void agentDeSuivi_reservationPassee_400EtInchangee() throws Exception {
        Reservation passee = reservationDeA(LocalDate.now().minusDays(3));

        agentModifie(agentSuivi, passee, "11:00", "12:00", 2, "REUNION")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("déjà commencé ou est passée")));

        verifierInchangee(passee);
    }

    @Test
    void gerant_reservationDejaPayee_400() throws Exception {
        // Le gérant passe par la même route : même règle
        Reservation payee = reservationRepository.save(new Reservation(
                salleA, clientA, LocalDate.now().plusDays(43), LocalTime.of(9, 0), LocalTime.of(10, 0),
                2, StatutReservation.CONFIRMEE, NatureReservation.REUNION, true));

        agentModifie(gerant, payee, "11:00", "12:00", 2, "REUNION")
                .andExpect(status().isBadRequest());

        verifierInchangee(payee);
    }

    // ---------- US6.2 (GDS-176) : prix de la réservation avant de la confirmer ----------

    /** Fixe le tarif d'un type de salle pour le test (annulé à la fin : @Transactional). */
    private void fixerTarif(TypeSalle type, String horaire, String journalier) {
        TarifSalle tarif = tarifSalleRepository.findByTypeSalle(type)
                .orElseGet(() -> new TarifSalle(type, BigDecimal.ONE, BigDecimal.ONE));
        tarif.setTarifHoraire(new BigDecimal(horaire));
        tarif.setTarifJournalier(new BigDecimal(journalier));
        tarifSalleRepository.save(tarif);
    }

    private ResultActions estimer(User qui, Long salleId, String debut, String fin) throws Exception {
        return mockMvc.perform(get("/api/reservations/estimation-prix")
                .param("salleId", String.valueOf(salleId))
                .param("heureDebut", debut)
                .param("heureFin", fin)
                .header("Authorization", "Bearer " + tokenPour(qui)));
    }

    private static BigDecimal lireMontant(String json, String chemin) {
        Object valeur = JsonPath.read(json, chemin);
        return new BigDecimal(valeur.toString());
    }

    @Test
    void estimationPrix_renvoieLePrixEtLeDetailDuCalcul() throws Exception {
        // CA2 / CA3 : 1 h 30 en salle de réunion à 30 DT/h = 45 DT
        fixerTarif(TypeSalle.SALLE_DE_REUNION, "30.000", "180.000");

        estimer(clientA, salleA.getId(), "09:00", "10:30")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.salleId").value(salleA.getId()))
                .andExpect(jsonPath("$.typeSalle").value("Salle de réunion"))
                .andExpect(jsonPath("$.dureeMinutes").value(90))
                .andExpect(jsonPath("$.tarifHoraire").value(30.0))
                .andExpect(jsonPath("$.tarifJournalier").value(180.0))
                .andExpect(jsonPath("$.prix").value(45.0))
                .andExpect(jsonPath("$.plafondJournalierApplique").value(false));
    }

    @Test
    void estimationPrix_plafonneeAuTarifJournalier() throws Exception {
        // CA2 : 2 h à 30 DT/h = 60 DT, mais le tarif journalier est 40 DT
        fixerTarif(TypeSalle.SALLE_DE_REUNION, "30.000", "40.000");

        estimer(clientA, salleA.getId(), "09:00", "11:00")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.prix").value(40.0))
                .andExpect(jsonPath("$.plafondJournalierApplique").value(true));
    }

    @Test
    void estimationPrix_creneauInvalide_400SansPrix() throws Exception {
        // CA5
        estimer(clientA, salleA.getId(), "10:00", "10:00")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.prix").doesNotExist())
                .andExpect(jsonPath("$.error").value("L'heure de fin doit être postérieure à l'heure de début."));
    }

    @Test
    void estimationPrix_sansTarifConfigure_404AvecMessageEtSansPrix() throws Exception {
        // CA5 : pas de faux « 0 DT »
        tarifSalleRepository.findByTypeSalle(TypeSalle.BOX_INDIVIDUEL).ifPresent(tarifSalleRepository::delete);

        estimer(clientA, salleB.getId(), "09:00", "10:00")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.prix").doesNotExist())
                .andExpect(jsonPath("$.error", containsString("Aucun tarif n'est configuré pour les salles de type « Box individuel »")));
    }

    @Test
    void estimationPrix_salleInconnue_404() throws Exception {
        estimer(clientA, 999_999L, "09:00", "10:00")
                .andExpect(status().isNotFound());
    }

    @Test
    void estimationPrix_reserveeAuxClients() throws Exception {
        estimer(agentSuivi, salleA.getId(), "09:00", "10:00")
                .andExpect(status().isForbidden());
    }

    @Test
    void estimationPrix_identiqueAuPrixEnregistreEtAuMontantDuPaiement() throws Exception {
        // CA4 : même prix avant confirmation, après confirmation et pour l'agent de paiement
        // (cas plafonné, le plus susceptible de diverger : 2 h à 30 DT/h = 60 DT -> 40 DT/jour)
        fixerTarif(TypeSalle.SALLE_DE_REUNION, "30.000", "40.000");
        LocalDate date = LocalDate.now().plusDays(50);

        String estimation = estimer(clientA, salleA.getId(), "09:00", "11:00")
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        String creation = mockMvc.perform(post("/api/reservations")
                        .header("Authorization", "Bearer " + tokenPour(clientA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"salleId":%d,"date":"%s","heureDebut":"09:00","heureFin":"11:00","nombrePersonnes":2,"nature":"REUNION"}
                                """.formatted(salleA.getId(), date)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Integer reservationId = JsonPath.read(creation, "$.id");

        // L'agent de suivi (ou le gérant) confirme la réservation avant qu'elle soit payable
        mockMvc.perform(patch("/api/suivi/reservations/" + reservationId + "/confirmer")
                        .header("Authorization", "Bearer " + tokenPour(agentSuivi)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("CONFIRMEE"));

        String aPayer = mockMvc.perform(get("/api/paiements/a-effectuer")
                        .header("Authorization", "Bearer " + tokenPour(gerant)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        BigDecimal prixEstime = lireMontant(estimation, "$.prix");
        assertThat(prixEstime).isEqualByComparingTo("40");
        assertThat(lireMontant(creation, "$.prix")).isEqualByComparingTo(prixEstime);
        // Un filtre JsonPath renvoie une liste : la ligne de notre réservation
        java.util.List<Object> montants = JsonPath.read(aPayer, "$[?(@.reservationId == " + reservationId + ")].montant");
        assertThat(montants).hasSize(1);
        assertThat(new BigDecimal(montants.get(0).toString())).isEqualByComparingTo(prixEstime);
    }

    // ---------- US6.1 : tarifs par type de salle ----------

    @Test
    void creerReservationClient_salleDeTypeSansTarif_estRefuseeEtRienNestEnregistre() throws Exception {
        // CA3 : aucun tarif configuré pour les salles de réunion -> la réservation est refusée
        tarifSalleRepository.findByTypeSalle(TypeSalle.SALLE_DE_REUNION).ifPresent(tarifSalleRepository::delete);
        long avant = reservationRepository.count();
        String date = LocalDate.now().plusDays(51).toString();

        mockMvc.perform(post("/api/reservations")
                        .header("Authorization", "Bearer " + tokenPour(clientA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"salleId":%d,"date":"%s","heureDebut":"09:00","heureFin":"10:00","nombrePersonnes":2,"nature":"REUNION"}
                                """.formatted(salleA.getId(), date)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("aucun tarif défini pour le type Salle de réunion")));

        assertThat(reservationRepository.count()).isEqualTo(avant);
    }

    @Test
    void creerReservationClient_puisChangementDeTarif_neChangePasLePrixDeLaReservation() throws Exception {
        // CA4 : le prix figé à la création ne bouge plus, même si le gérant change le tarif ensuite
        fixerTarif(TypeSalle.SALLE_DE_REUNION, "10.000", "80.000");
        String date = LocalDate.now().plusDays(52).toString();

        String creation = mockMvc.perform(post("/api/reservations")
                        .header("Authorization", "Bearer " + tokenPour(clientA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"salleId":%d,"date":"%s","heureDebut":"09:00","heureFin":"10:00","nombrePersonnes":2,"nature":"REUNION"}
                                """.formatted(salleA.getId(), date)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        assertThat(lireMontant(creation, "$.prix")).isEqualByComparingTo("10");

        // Le gérant double le tarif horaire APRÈS la création
        fixerTarif(TypeSalle.SALLE_DE_REUNION, "20.000", "160.000");

        mockMvc.perform(get("/api/reservations/me")
                        .header("Authorization", "Bearer " + tokenPour(clientA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aVenir[?(@.date == '" + date + "')].prix").value(org.hamcrest.Matchers.contains(10.0)));
    }

    @Test
    void creerReservationClient_puisChangementDeTarif_gardeLeTarifApplique10EnBaseEtDansMesReservations() throws Exception {
        // CA4 (GDS-xxx) : pas seulement le prix total, mais le tarif horaire/journalier EN VIGUEUR
        // à la création doit lui aussi rester figé sur la réservation et dans l'API.
        fixerTarif(TypeSalle.SALLE_DE_REUNION, "10.000", "80.000");
        String date = LocalDate.now().plusDays(53).toString();

        String creation = mockMvc.perform(post("/api/reservations")
                        .header("Authorization", "Bearer " + tokenPour(clientA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"salleId":%d,"date":"%s","heureDebut":"09:00","heureFin":"10:00","nombrePersonnes":2,"nature":"REUNION"}
                                """.formatted(salleA.getId(), date)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Integer reservationId = JsonPath.read(creation, "$.id");

        // Le gérant double le tarif horaire APRÈS la création
        fixerTarif(TypeSalle.SALLE_DE_REUNION, "20.000", "160.000");

        // En base : la réservation garde le tarif de 10 DT/h, pas le nouveau de 20 DT/h
        Reservation enBase = reservationRepository.findById(reservationId.longValue()).orElseThrow();
        assertThat(enBase.getTarifHoraireApplique()).isEqualByComparingTo("10.000");
        assertThat(enBase.getTarifJournalierApplique()).isEqualByComparingTo("80.000");

        // Et dans la réponse de GET /api/reservations/me, utilisée par « Mes réservations »
        mockMvc.perform(get("/api/reservations/me")
                        .header("Authorization", "Bearer " + tokenPour(clientA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aVenir[?(@.date == '" + date + "')].tarifHoraireApplique")
                        .value(org.hamcrest.Matchers.contains(10.0)))
                .andExpect(jsonPath("$.aVenir[?(@.date == '" + date + "')].tarifJournalierApplique")
                        .value(org.hamcrest.Matchers.contains(80.0)));
    }

    @Test
    void reservationSansTarifFigeEnBase_neRecalculeRienEtRenvoieNullDansMesReservations() throws Exception {
        // Réservation « ancienne » créée directement en base (comme avant US6.1), sans tarif figé
        fixerTarif(TypeSalle.SALLE_DE_REUNION, "15.000", "90.000");
        LocalDate date = LocalDate.now().plusDays(54);
        reservationRepository.save(new Reservation(
                salleA, clientA, date, LocalTime.of(9, 0), LocalTime.of(10, 0),
                2, StatutReservation.CONFIRMEE, NatureReservation.REUNION, false));

        mockMvc.perform(get("/api/reservations/me")
                        .header("Authorization", "Bearer " + tokenPour(clientA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aVenir[?(@.date == '" + date + "')].tarifHoraireApplique")
                        .value(org.hamcrest.Matchers.contains((Object) null)))
                .andExpect(jsonPath("$.aVenir[?(@.date == '" + date + "')].tarifJournalierApplique")
                        .value(org.hamcrest.Matchers.contains((Object) null)));
    }

    // ---------- Le client ne peut pas réserver une date/heure déjà commencée ou passée ----------

    @Test
    void creerReservationClient_dateDansLePasse_estRefusee() throws Exception {
        long avant = reservationRepository.count();
        String body = """
                {"salleId":%d,"date":"%s","heureDebut":"09:00","heureFin":"10:00","nombrePersonnes":2,"nature":"REUNION"}
                """.formatted(salleA.getId(), LocalDate.now().minusDays(1));

        mockMvc.perform(post("/api/reservations")
                        .header("Authorization", "Bearer " + tokenPour(clientA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("déjà commencé ou passé")));

        assertThat(reservationRepository.count()).isEqualTo(avant);
    }

    @Test
    void modifierReservationClient_versUneDateDansLePasse_estRefuseeEtInchangee() throws Exception {
        LocalDate date = LocalDate.now().plusDays(55);
        Reservation existante = reservationRepository.save(new Reservation(
                salleA, clientA, date, LocalTime.of(9, 0), LocalTime.of(10, 0),
                2, StatutReservation.CONFIRMEE, NatureReservation.REUNION, false));

        String body = """
                {"salleId":%d,"date":"%s","heureDebut":"09:00","heureFin":"10:00","nombrePersonnes":2,"nature":"REUNION"}
                """.formatted(salleA.getId(), LocalDate.now().minusDays(1));

        mockMvc.perform(put("/api/reservations/" + existante.getId())
                        .header("Authorization", "Bearer " + tokenPour(clientA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("déjà commencé ou passé")));

        verifierInchangee(existante);
    }

    // ---------- Le client peut annuler une réservation non payée, non commencée/passée ----------

    @Test
    void annulerReservationClient_reservationFutureNonPayee_estAnnuleeEtLibereLeCreneau() throws Exception {
        LocalDate date = LocalDate.now().plusDays(56);
        Reservation existante = reservationRepository.save(new Reservation(
                salleA, clientA, date, LocalTime.of(9, 0), LocalTime.of(10, 0),
                2, StatutReservation.CONFIRMEE, NatureReservation.REUNION, false));

        mockMvc.perform(patch("/api/reservations/" + existante.getId() + "/annulation")
                        .header("Authorization", "Bearer " + tokenPour(clientA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("ANNULEE"))
                .andExpect(jsonPath("$.libelleStatut").value("Annulée"));

        assertThat(reservationRepository.findById(existante.getId()).orElseThrow().getStatut())
                .isEqualTo(StatutReservation.ANNULEE);

        // Le créneau libéré est de nouveau réservable par un autre client
        String body = """
                {"salleId":%d,"date":"%s","heureDebut":"09:00","heureFin":"10:00","nombrePersonnes":1,"nature":"REUNION"}
                """.formatted(salleA.getId(), date);
        mockMvc.perform(post("/api/reservations")
                        .header("Authorization", "Bearer " + tokenPour(clientB))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());
    }

    @Test
    void annulerReservationClient_dejaPayee_estRefusee() throws Exception {
        LocalDate date = LocalDate.now().plusDays(57);
        Reservation payee = reservationRepository.save(new Reservation(
                salleA, clientA, date, LocalTime.of(9, 0), LocalTime.of(10, 0),
                2, StatutReservation.CONFIRMEE, NatureReservation.REUNION, true));

        mockMvc.perform(patch("/api/reservations/" + payee.getId() + "/annulation")
                        .header("Authorization", "Bearer " + tokenPour(clientA)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("déjà payée")));

        assertThat(reservationRepository.findById(payee.getId()).orElseThrow().getStatut())
                .isEqualTo(StatutReservation.CONFIRMEE);
    }

    @Test
    void annulerReservationClient_dejaCommenceeOuPassee_estRefusee() throws Exception {
        Reservation passee = reservationRepository.save(new Reservation(
                salleA, clientA, LocalDate.now().minusDays(1), LocalTime.of(9, 0), LocalTime.of(10, 0),
                2, StatutReservation.CONFIRMEE, NatureReservation.REUNION, false));

        mockMvc.perform(patch("/api/reservations/" + passee.getId() + "/annulation")
                        .header("Authorization", "Bearer " + tokenPour(clientA)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("passée")));

        assertThat(reservationRepository.findById(passee.getId()).orElseThrow().getStatut())
                .isEqualTo(StatutReservation.CONFIRMEE);
    }

    @Test
    void annulerReservationClient_dejaAnnulee_estRefusee() throws Exception {
        LocalDate date = LocalDate.now().plusDays(58);
        Reservation annulee = reservationRepository.save(new Reservation(
                salleA, clientA, date, LocalTime.of(9, 0), LocalTime.of(10, 0),
                2, StatutReservation.ANNULEE, NatureReservation.REUNION, false));

        mockMvc.perform(patch("/api/reservations/" + annulee.getId() + "/annulation")
                        .header("Authorization", "Bearer " + tokenPour(clientA)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("déjà annulée")));
    }

    @Test
    void annulerReservationClient_reservationDUnAutreClient_estInterdite() throws Exception {
        LocalDate date = LocalDate.now().plusDays(59);
        Reservation deB = reservationRepository.save(new Reservation(
                salleA, clientB, date, LocalTime.of(9, 0), LocalTime.of(10, 0),
                2, StatutReservation.CONFIRMEE, NatureReservation.REUNION, false));

        mockMvc.perform(patch("/api/reservations/" + deB.getId() + "/annulation")
                        .header("Authorization", "Bearer " + tokenPour(clientA)))
                .andExpect(status().isForbidden());

        assertThat(reservationRepository.findById(deB.getId()).orElseThrow().getStatut())
                .isEqualTo(StatutReservation.CONFIRMEE);
    }

    @Test
    void annulerReservation_reserveeAuxClients() throws Exception {
        LocalDate date = LocalDate.now().plusDays(60);
        Reservation existante = reservationRepository.save(new Reservation(
                salleA, clientA, date, LocalTime.of(9, 0), LocalTime.of(10, 0),
                2, StatutReservation.CONFIRMEE, NatureReservation.REUNION, false));

        mockMvc.perform(patch("/api/reservations/" + existante.getId() + "/annulation")
                        .header("Authorization", "Bearer " + tokenPour(agentSuivi)))
                .andExpect(status().isForbidden());
    }
}
