package com.calmaspace.gestionsalles.service;

import com.calmaspace.gestionsalles.dto.ClientReservationsResponse;
import com.calmaspace.gestionsalles.model.NatureReservation;
import com.calmaspace.gestionsalles.model.Reservation;
import com.calmaspace.gestionsalles.model.Role;
import com.calmaspace.gestionsalles.model.Salle;
import com.calmaspace.gestionsalles.model.StatutReservation;
import com.calmaspace.gestionsalles.model.TypeSalle;
import com.calmaspace.gestionsalles.model.User;
import com.calmaspace.gestionsalles.repository.ReservationRepository;
import com.calmaspace.gestionsalles.repository.SalleRepository;
import com.calmaspace.gestionsalles.repository.TarifSalleRepository;
import com.calmaspace.gestionsalles.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReservationServiceTest {

    @Mock
    private ReservationRepository reservationRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private SalleRepository salleRepository;

    @Mock
    private TarifSalleRepository tarifSalleRepository;

    @Mock
    private ReservationValidator reservationValidator;

    @Mock
    private ParametresService parametresService;

    @InjectMocks
    private ReservationService reservationService;

    private User client;
    private Salle salleHorizon;
    private Salle boxAlpha;

    @BeforeEach
    void setUp() {
        client = new User();
        client.setId(10L);
        client.setEmail("client@test.com");
        client.setRole(Role.CLIENT);

        salleHorizon = new Salle("Salle Horizon", TypeSalle.SALLE_DE_REUNION, 10, Set.of("Vidéoprojecteur"));
        salleHorizon.setId(1L);

        boxAlpha = new Salle("Box Alpha", TypeSalle.BOX_INDIVIDUEL, 1, Set.of("Écran"));
        boxAlpha.setId(2L);
    }

    @Test
    void getMesReservations_separeEtTrieCorrectementAVenirEtPassees() {
        LocalDateTime maintenant = LocalDateTime.of(2026, 12, 2, 14, 0);

        Reservation passeeAncienne = creerReservation(
                1L, boxAlpha, LocalDate.of(2026, 11, 20), LocalTime.of(9, 0), LocalTime.of(11, 0),
                NatureReservation.REVISION_PERSONNELLE, true);
        Reservation passeeRecente = creerReservation(
                2L, salleHorizon, LocalDate.of(2026, 12, 2), LocalTime.of(10, 0), LocalTime.of(12, 0),
                NatureReservation.REUNION, false);
        Reservation futureLointaine = creerReservation(
                3L, salleHorizon, LocalDate.of(2026, 12, 10), LocalTime.of(15, 0), LocalTime.of(17, 0),
                NatureReservation.FORMATION_GROUPE, true);
        Reservation futureProche = creerReservation(
                4L, boxAlpha, LocalDate.of(2026, 12, 2), LocalTime.of(16, 0), LocalTime.of(18, 0),
                NatureReservation.TACHE_PERSONNELLE, false);

        when(userRepository.findByEmailIgnoreCase("client@test.com")).thenReturn(Optional.of(client));
        when(reservationRepository.findByClientIdWithSalle(10L))
                .thenReturn(List.of(passeeAncienne, futureLointaine, passeeRecente, futureProche));

        ClientReservationsResponse response = reservationService.getMesReservations("client@test.com", maintenant);

        assertThat(response.aVenir()).hasSize(2);
        assertThat(response.aVenir().get(0).id()).isEqualTo(4L);
        assertThat(response.aVenir().get(0).salleNom()).isEqualTo("Box Alpha");
        assertThat(response.aVenir().get(0).libelleNature()).isEqualTo("Tâche personnelle");
        assertThat(response.aVenir().get(0).payee()).isFalse();
        assertThat(response.aVenir().get(1).id()).isEqualTo(3L);
        assertThat(response.aVenir().get(1).payee()).isTrue();

        assertThat(response.passees()).hasSize(2);
        assertThat(response.passees().get(0).id()).isEqualTo(2L);
        assertThat(response.passees().get(1).id()).isEqualTo(1L);
    }

    @Test
    void getMesReservations_retourneListesVidesQuandAucuneReservation() {
        when(userRepository.findByEmailIgnoreCase("client@test.com")).thenReturn(Optional.of(client));
        when(reservationRepository.findByClientIdWithSalle(10L)).thenReturn(List.of());

        ClientReservationsResponse response = reservationService.getMesReservations(
                "client@test.com", LocalDateTime.of(2026, 12, 2, 14, 0));

        assertThat(response.aVenir()).isEmpty();
        assertThat(response.passees()).isEmpty();
    }

    // ---------- Le client ne peut pas réserver un créneau déjà commencé ou passé ----------

    @Test
    void validerReservationDansLeFutur_dateDejaPassee_estRefusee() {
        LocalDateTime maintenant = LocalDateTime.of(2026, 12, 2, 14, 0);

        assertThatThrownBy(() -> reservationService.validerReservationDansLeFutur(
                LocalDate.of(2026, 12, 1), LocalTime.of(9, 0), maintenant))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("déjà commencé ou passé");
    }

    @Test
    void validerReservationDansLeFutur_memeJourHeureDejaCommencee_estRefusee() {
        LocalDateTime maintenant = LocalDateTime.of(2026, 12, 2, 14, 0);

        assertThatThrownBy(() -> reservationService.validerReservationDansLeFutur(
                LocalDate.of(2026, 12, 2), LocalTime.of(13, 59), maintenant))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void validerReservationDansLeFutur_exactementMaintenant_estRefusee() {
        LocalDateTime maintenant = LocalDateTime.of(2026, 12, 2, 14, 0);

        // Pas d'égalité acceptée : le créneau doit commencer APRÈS l'instant présent
        assertThatThrownBy(() -> reservationService.validerReservationDansLeFutur(
                LocalDate.of(2026, 12, 2), LocalTime.of(14, 0), maintenant))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void validerReservationDansLeFutur_memeJourHeureFuture_estAcceptee() {
        LocalDateTime maintenant = LocalDateTime.of(2026, 12, 2, 14, 0);

        reservationService.validerReservationDansLeFutur(
                LocalDate.of(2026, 12, 2), LocalTime.of(14, 1), maintenant);
        // Aucune exception levée : le créneau est accepté
    }

    @Test
    void validerReservationDansLeFutur_dateFuture_estAcceptee() {
        LocalDateTime maintenant = LocalDateTime.of(2026, 12, 2, 14, 0);

        reservationService.validerReservationDansLeFutur(
                LocalDate.of(2026, 12, 3), LocalTime.of(0, 0), maintenant);
    }

    private Reservation creerReservation(
            Long id,
            Salle salle,
            LocalDate date,
            LocalTime debut,
            LocalTime fin,
            NatureReservation nature,
            boolean payee
    ) {
        Reservation reservation = new Reservation(
                salle, client, date, debut, fin, 1, StatutReservation.CONFIRMEE, nature, payee);
        reservation.setId(id);
        return reservation;
    }
}
