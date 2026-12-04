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
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests d'intégration US5.4 : réservation de groupe avec nombre de participants.
 * CA1 saisie du nombre, CA2 refus au-delà de la capacité, CA3 entier >= 1,
 * CA4 nombre conservé et visible dans le planning.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ReservationGroupeControllerTest {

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
    private Salle salleDe8;

    @BeforeEach
    void setUp() {
        client = creerUtilisateur("client.groupe@test.com", "Ben Ali", "Sami", Role.CLIENT);
        agentSuivi = creerUtilisateur("suivi.groupe@test.com", "Suivi", "Lea", Role.AGENT_SUIVI);
        salleDe8 = salleRepository.save(
                new Salle("Salle Groupe 8", TypeSalle.SALLE_DE_REUNION, 8, Set.of("Tableau blanc")));
    }

    // ---------- CA1 + CA4 : le nombre est enregistré et renvoyé ----------

    @Test
    void creer_groupeEgalALaCapacite_estAccepteEtNombreConserve() throws Exception {
        String date = LocalDate.now().plusDays(3).toString();

        reserverCommeClient(body(salleDe8.getId(), date, "09:00", "11:00", "8"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombrePersonnes").value(8));

        // Le nombre est bien conservé en base
        assertThat(reservationRepository.findByClientIdWithSalle(client.getId()))
                .singleElement()
                .extracting(Reservation::getNombrePersonnes)
                .isEqualTo(8);

        // ... et visible dans « Mes réservations »
        mockMvc.perform(get("/api/reservations/me").header("Authorization", bearer(client)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aVenir[0].nombrePersonnes").value(8));
    }

    // ---------- CA2 : capacité dépassée ----------

    @Test
    void creer_groupeDepassantLaCapacite_estRefuseAvecLaCapaciteDansLeMessage() throws Exception {
        String date = LocalDate.now().plusDays(3).toString();

        reserverCommeClient(body(salleDe8.getId(), date, "09:00", "11:00", "9"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("8 personnes maximum")));

        assertThat(reservationRepository.findByClientIdWithSalle(client.getId())).isEmpty();
    }

    @Test
    void modifier_enAugmentantLeGroupeAuDelaDeLaCapacite_estRefuse() throws Exception {
        LocalDate date = LocalDate.now().plusDays(4);
        Reservation existante = reservationRepository.save(new Reservation(
                salleDe8, client, date, LocalTime.of(10, 0), LocalTime.of(11, 0),
                4, StatutReservation.CONFIRMEE, NatureReservation.REUNION, false));

        mockMvc.perform(put("/api/reservations/" + existante.getId())
                        .header("Authorization", bearer(client))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(salleDe8.getId(), date.toString(), "10:00", "11:00", "12")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("8 personnes maximum")));

        assertThat(reservationRepository.findById(existante.getId()).orElseThrow().getNombrePersonnes())
                .isEqualTo(4);
    }

    @Test
    void agentDeSuivi_estSoumisALaMemeRegleDeCapacite() throws Exception {
        String bodyAgent = """
                {"clientEmail":"client.groupe@test.com","salleId":%d,"date":"%s","heureDebut":"09:00","heureFin":"10:00","nombrePersonnes":20,"nature":"REUNION"}
                """.formatted(salleDe8.getId(), LocalDate.now().plusDays(2));

        mockMvc.perform(post("/api/suivi/reservations")
                        .header("Authorization", bearer(agentSuivi))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyAgent))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("8 personnes maximum")));
    }

    // ---------- CA3 : entier >= 1 ----------

    @Test
    void creer_avecZeroOuNegatif_estRefuseSurLeChampNombrePersonnes() throws Exception {
        String date = LocalDate.now().plusDays(3).toString();

        for (String valeur : new String[]{"0", "-3"}) {
            reserverCommeClient(body(salleDe8.getId(), date, "09:00", "10:00", valeur))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fields.nombrePersonnes", containsString("entier supérieur ou égal à 1")));
        }
    }

    @Test
    void creer_avecNombreDecimal_estRefuseAuLieuDEtreTronque() throws Exception {
        // Sans la config accept-float-as-int=false, Jackson transformerait 2.5 en 2 sans prévenir
        reserverCommeClient(body(salleDe8.getId(), LocalDate.now().plusDays(3).toString(), "09:00", "10:00", "2.5"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.nombrePersonnes", containsString("entier")));

        assertThat(reservationRepository.findByClientIdWithSalle(client.getId())).isEmpty();
    }

    @Test
    void creer_avecTexteAuLieuDUnNombre_estRefuse() throws Exception {
        reserverCommeClient(body(salleDe8.getId(), LocalDate.now().plusDays(3).toString(), "09:00", "10:00", "\"cinq\""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.nombrePersonnes").exists());
    }

    // ---------- CA4 : visible dans le planning de l'agent de suivi ----------

    @Test
    void planning_afficheLesReservationsDuJourAvecLeNombreDeParticipants() throws Exception {
        // Date lointaine : le DataSeeder crée déjà des réservations autour d'aujourd'hui
        LocalDate jour = LocalDate.now().plusDays(40);
        Salle box = salleRepository.save(new Salle("Box Planning", TypeSalle.BOX_INDIVIDUEL, 1, Set.of()));

        reservationRepository.save(new Reservation(salleDe8, client, jour,
                LocalTime.of(14, 0), LocalTime.of(16, 0), 6, StatutReservation.CONFIRMEE, NatureReservation.FORMATION_GROUPE, false));
        reservationRepository.save(new Reservation(salleDe8, client, jour,
                LocalTime.of(9, 0), LocalTime.of(10, 0), 3, StatutReservation.CONFIRMEE, NatureReservation.REUNION, false));
        reservationRepository.save(new Reservation(box, client, jour,
                LocalTime.of(8, 0), LocalTime.of(9, 0), 1, StatutReservation.CONFIRMEE, NatureReservation.REVISION_PERSONNELLE, false));
        // Ne doivent PAS apparaître : un autre jour, et une réservation annulée
        reservationRepository.save(new Reservation(salleDe8, client, jour.plusDays(1),
                LocalTime.of(9, 0), LocalTime.of(10, 0), 5, StatutReservation.CONFIRMEE, NatureReservation.REUNION, false));
        reservationRepository.save(new Reservation(salleDe8, client, jour,
                LocalTime.of(17, 0), LocalTime.of(18, 0), 7, StatutReservation.ANNULEE, NatureReservation.REUNION, false));

        mockMvc.perform(get("/api/suivi/reservations")
                        .param("date", jour.toString())
                        .header("Authorization", bearer(agentSuivi)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                // Trié par salle (Box Planning < Salle Groupe 8) puis par heure
                .andExpect(jsonPath("$[0].salleNom").value("Box Planning"))
                .andExpect(jsonPath("$[0].nombrePersonnes").value(1))
                .andExpect(jsonPath("$[1].salleNom").value("Salle Groupe 8"))
                .andExpect(jsonPath("$[1].heureDebut").value("09:00:00"))
                .andExpect(jsonPath("$[1].nombrePersonnes").value(3))
                .andExpect(jsonPath("$[2].nombrePersonnes").value(6))
                .andExpect(jsonPath("$[2].salleCapacite").value(8))
                .andExpect(jsonPath("$[2].libelleNature").value("Formation de groupe"))
                .andExpect(jsonPath("$[2].client").value("Sami Ben Ali"))
                // US5.10 : email (pour modifier la réservation) et type de salle
                .andExpect(jsonPath("$[2].clientEmail").value("client.groupe@test.com"))
                .andExpect(jsonPath("$[0].typeSalle").value("Box individuel"))
                .andExpect(jsonPath("$[0].payee").value(false));
    }

    @Test
    void planning_sansParametre_afficheLaDateDuJour() throws Exception {
        reservationRepository.save(new Reservation(salleDe8, client, LocalDate.now(),
                LocalTime.of(9, 0), LocalTime.of(10, 0), 5, StatutReservation.CONFIRMEE, NatureReservation.REUNION, false));

        mockMvc.perform(get("/api/suivi/reservations").header("Authorization", bearer(agentSuivi)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].date", everyItem(is(LocalDate.now().toString()))))
                .andExpect(jsonPath("$[?(@.salleNom == 'Salle Groupe 8')].nombrePersonnes", contains(5)));
    }

    @Test
    void planning_estInterditAuClient() throws Exception {
        mockMvc.perform(get("/api/suivi/reservations").header("Authorization", bearer(client)))
                .andExpect(status().isForbidden());
    }

    // ---------- utilitaires ----------

    private ResultActions reserverCommeClient(String body) throws Exception {
        return mockMvc.perform(post("/api/reservations")
                .header("Authorization", bearer(client))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    /** nombrePersonnes est passé tel quel dans le JSON pour pouvoir tester 2.5 ou "cinq". */
    private String body(Long salleId, String date, String debut, String fin, String nombrePersonnesJson) {
        return """
                {"salleId":%d,"date":"%s","heureDebut":"%s","heureFin":"%s","nombrePersonnes":%s,"nature":"REUNION"}
                """.formatted(salleId, date, debut, fin, nombrePersonnesJson);
    }

    private String bearer(User user) {
        return "Bearer " + jwtService.generateToken(user.getEmail(), Map.of("role", user.getRole().name()));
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
}
