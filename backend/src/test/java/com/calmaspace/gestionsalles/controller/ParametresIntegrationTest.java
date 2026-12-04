package com.calmaspace.gestionsalles.controller;

import com.calmaspace.gestionsalles.model.NatureReservation;
import com.calmaspace.gestionsalles.model.Parametres;
import com.calmaspace.gestionsalles.model.Reservation;
import com.calmaspace.gestionsalles.model.Role;
import com.calmaspace.gestionsalles.model.Salle;
import com.calmaspace.gestionsalles.model.StatutReservation;
import com.calmaspace.gestionsalles.model.TypeSalle;
import com.calmaspace.gestionsalles.model.User;
import com.calmaspace.gestionsalles.repository.ParametresRepository;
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
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests d'intégration US5.1 : les paramètres d'exploitation (horaires, durée maximale,
 * battement) sont persistés et s'appliquent automatiquement aux nouvelles réservations (CA3),
 * sans jamais modifier les réservations déjà confirmées (CA4).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ParametresIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SalleRepository salleRepository;

    @Autowired
    private ReservationRepository reservationRepository;

    @Autowired
    private ParametresRepository parametresRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private User gerant;
    private User client;
    private Salle salle;

    @BeforeEach
    void setUp() {
        gerant = creerUtilisateur("gerant.param@test.com", Role.GERANT);
        client = creerUtilisateur("client.param@test.com", Role.CLIENT);
        salle = salleRepository.save(new Salle("Salle Paramètres", TypeSalle.SALLE_DE_REUNION, 8, Set.of()));

        // Repart systématiquement des valeurs par défaut avant chaque scénario, indépendamment
        // de l'ordre d'exécution des tests.
        Parametres parametres = parametresRepository.findById(Parametres.ID_UNIQUE).orElseThrow();
        parametres.setHeureOuverture(LocalTime.of(8, 0));
        parametres.setHeureFermeture(LocalTime.of(22, 0));
        parametres.setDureeMaxMinutes(120);
        parametres.setBattementMinutes(15);
        parametresRepository.save(parametres);
    }

    private User creerUtilisateur(String email, Role role) {
        User user = new User();
        user.setEmail(email);
        user.setNom("Test");
        user.setPrenom("Param");
        user.setTelephone("0600000000");
        user.setProfilType("Standard");
        user.setPassword(passwordEncoder.encode("Password123!"));
        user.setRole(role);
        return userRepository.save(user);
    }

    private String tokenPour(User user) {
        return jwtService.generateToken(user.getEmail(), Map.of("role", user.getRole().name()));
    }

    // ----- CA2 : validation, aucun enregistrement si invalide -----

    @Test
    void modifierParametres_fermetureAnterieureOuEgaleAOuverture_estRefuseeEtNeModifieRien() throws Exception {
        String body = """
                {"heureOuverture":"10:00","heureFermeture":"10:00","dureeMaxMinutes":120,"battementMinutes":15}
                """;

        mockMvc.perform(put("/api/parametres")
                        .header("Authorization", "Bearer " + tokenPour(gerant))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());

        Parametres parametres = parametresRepository.findById(Parametres.ID_UNIQUE).orElseThrow();
        assertThat(parametres.getHeureOuverture()).isEqualTo(LocalTime.of(8, 0));
        assertThat(parametres.getHeureFermeture()).isEqualTo(LocalTime.of(22, 0));
    }

    @Test
    void modifierParametres_dureeMaxNegative_estRefuseeEtNeModifieRien() throws Exception {
        String body = """
                {"heureOuverture":"08:00","heureFermeture":"22:00","dureeMaxMinutes":-10,"battementMinutes":15}
                """;

        mockMvc.perform(put("/api/parametres")
                        .header("Authorization", "Bearer " + tokenPour(gerant))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());

        Parametres parametres = parametresRepository.findById(Parametres.ID_UNIQUE).orElseThrow();
        assertThat(parametres.getDureeMaxMinutes()).isEqualTo(120);
    }

    @Test
    void modifierParametres_battementNegatif_estRefuseeEtNeModifieRien() throws Exception {
        String body = """
                {"heureOuverture":"08:00","heureFermeture":"22:00","dureeMaxMinutes":120,"battementMinutes":-5}
                """;

        mockMvc.perform(put("/api/parametres")
                        .header("Authorization", "Bearer " + tokenPour(gerant))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());

        Parametres parametres = parametresRepository.findById(Parametres.ID_UNIQUE).orElseThrow();
        assertThat(parametres.getBattementMinutes()).isEqualTo(15);
    }

    @Test
    void getParametres_refusePourRoleNonGerant() throws Exception {
        mockMvc.perform(get("/api/parametres")
                        .header("Authorization", "Bearer " + tokenPour(client)))
                .andExpect(status().isForbidden());
    }

    // ----- CA3 : les nouvelles valeurs s'appliquent aux réservations créées après coup -----

    @Test
    void changerLeBattementDe15A30_refuseUneNouvelleReservationDansLes30Minutes() throws Exception {
        LocalDate dateFuture = LocalDate.now().plusDays(20);
        reservationRepository.save(new Reservation(
                salle, client, dateFuture, LocalTime.of(10, 0), LocalTime.of(11, 0),
                2, StatutReservation.CONFIRMEE, NatureReservation.REUNION, false));

        mockMvc.perform(put("/api/parametres")
                        .header("Authorization", "Bearer " + tokenPour(gerant))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"heureOuverture":"08:00","heureFermeture":"22:00","dureeMaxMinutes":120,"battementMinutes":30}
                                """))
                .andExpect(status().isOk());

        // 11:20 est à 20 min de la fin de l'existante : refusé avec un battement de 30 min,
        // alors qu'il aurait été accepté avec l'ancien battement de 15 min.
        String bodyDansLeNouveauBattement = """
                {"salleId":%d,"date":"%s","heureDebut":"11:20","heureFin":"12:00","nombrePersonnes":1,"nature":"REVISION_PERSONNELLE"}
                """.formatted(salle.getId(), dateFuture);

        mockMvc.perform(post("/api/reservations")
                        .header("Authorization", "Bearer " + tokenPour(client))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyDansLeNouveauBattement))
                .andExpect(status().isConflict());
    }

    @Test
    void changerLaFermetureA18h_refuseUneReservationDe17h30A19h() throws Exception {
        LocalDate dateFuture = LocalDate.now().plusDays(21);

        mockMvc.perform(put("/api/parametres")
                        .header("Authorization", "Bearer " + tokenPour(gerant))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"heureOuverture":"08:00","heureFermeture":"18:00","dureeMaxMinutes":120,"battementMinutes":15}
                                """))
                .andExpect(status().isOk());

        String body = """
                {"salleId":%d,"date":"%s","heureDebut":"17:30","heureFin":"19:00","nombrePersonnes":1,"nature":"REVISION_PERSONNELLE"}
                """.formatted(salle.getId(), dateFuture);

        mockMvc.perform(post("/api/reservations")
                        .header("Authorization", "Bearer " + tokenPour(client))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    void changerLaDureeMaxA60_refuseUneReservationDe90MinEtAccepteSiDureeMaxEstZero() throws Exception {
        LocalDate dateFuture = LocalDate.now().plusDays(22);

        mockMvc.perform(put("/api/parametres")
                        .header("Authorization", "Bearer " + tokenPour(gerant))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"heureOuverture":"08:00","heureFermeture":"22:00","dureeMaxMinutes":60,"battementMinutes":15}
                                """))
                .andExpect(status().isOk());

        String body90min = """
                {"salleId":%d,"date":"%s","heureDebut":"09:00","heureFin":"10:30","nombrePersonnes":1,"nature":"REVISION_PERSONNELLE"}
                """.formatted(salle.getId(), dateFuture);

        mockMvc.perform(post("/api/reservations")
                        .header("Authorization", "Bearer " + tokenPour(client))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body90min))
                .andExpect(status().isBadRequest());

        // dureeMax = 0 => aucune limite : la même réservation de 90 min est désormais acceptée
        mockMvc.perform(put("/api/parametres")
                        .header("Authorization", "Bearer " + tokenPour(gerant))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"heureOuverture":"08:00","heureFermeture":"22:00","dureeMaxMinutes":0,"battementMinutes":15}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/reservations")
                        .header("Authorization", "Bearer " + tokenPour(client))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body90min))
                .andExpect(status().isCreated());
    }

    // ----- CA4 : les réservations déjà confirmées restent inchangées -----

    @Test
    void changerLaFermetureA18h_neModifiePasUneReservationConfirmeeDe19hA21h() throws Exception {
        LocalDate dateFuture = LocalDate.now().plusDays(23);
        Reservation existante = reservationRepository.save(new Reservation(
                salle, client, dateFuture, LocalTime.of(19, 0), LocalTime.of(21, 0),
                2, StatutReservation.CONFIRMEE, NatureReservation.REUNION, false));

        mockMvc.perform(put("/api/parametres")
                        .header("Authorization", "Bearer " + tokenPour(gerant))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"heureOuverture":"08:00","heureFermeture":"18:00","dureeMaxMinutes":120,"battementMinutes":15}
                                """))
                .andExpect(status().isOk());

        Reservation rechargee = reservationRepository.findById(existante.getId()).orElseThrow();
        assertThat(rechargee.getHeureDebut()).isEqualTo(LocalTime.of(19, 0));
        assertThat(rechargee.getHeureFin()).isEqualTo(LocalTime.of(21, 0));
        assertThat(rechargee.getStatut()).isEqualTo(StatutReservation.CONFIRMEE);
    }
}
