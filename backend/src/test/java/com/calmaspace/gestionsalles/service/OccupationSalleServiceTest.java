package com.calmaspace.gestionsalles.service;

import com.calmaspace.gestionsalles.dto.CreneauOccupationResponse.StatutCreneauOccupation;
import com.calmaspace.gestionsalles.dto.OccupationSalleResponse;
import com.calmaspace.gestionsalles.model.Parametres;
import com.calmaspace.gestionsalles.model.Reservation;
import com.calmaspace.gestionsalles.model.Salle;
import com.calmaspace.gestionsalles.model.StatutReservation;
import com.calmaspace.gestionsalles.model.TypeSalle;
import com.calmaspace.gestionsalles.model.User;
import com.calmaspace.gestionsalles.repository.ReservationRepository;
import com.calmaspace.gestionsalles.repository.SalleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OccupationSalleServiceTest {

    @Mock
    private SalleService salleService;

    @Mock
    private SalleRepository salleRepository;

    @Mock
    private ReservationRepository reservationRepository;

    @Mock
    private ParametresService parametresService;

    @InjectMocks
    private OccupationSalleService occupationSalleService;

    private Salle salle;
    private Parametres parametres;

    @BeforeEach
    void setUp() {
        salle = new Salle("Salle Horizon", TypeSalle.SALLE_DE_REUNION, 10, Set.of("Écran"));
        salle.setId(1L);
        parametres = new Parametres(LocalTime.of(8, 0), LocalTime.of(22, 0), 120, 15);
    }

    @Test
    void calculerOccupation_decoupeHorsOuvertureLibreEtOccupe() {
        LocalDate date = LocalDate.of(2026, 12, 10);
        User client = new User();
        client.setNom("SecretNom");

        Reservation r1 = new Reservation(
                salle, client, date, LocalTime.of(10, 0), LocalTime.of(12, 0), 4, StatutReservation.CONFIRMEE);
        Reservation r2 = new Reservation(
                salle, client, date, LocalTime.of(14, 0), LocalTime.of(15, 30), 2, StatutReservation.CONFIRMEE);

        when(salleService.trouverDetailsActifs(1L)).thenReturn(salle);
        when(parametresService.getParametres()).thenReturn(parametres);
        when(reservationRepository.findBySalleIdAndDateAndStatutNotOrderByHeureDebutAsc(
                1L, date, StatutReservation.ANNULEE))
                .thenReturn(List.of(r1, r2));

        OccupationSalleResponse response = occupationSalleService.calculerOccupation(1L, date);

        assertThat(response.salleNom()).isEqualTo("Salle Horizon");
        assertThat(response.creneaux()).hasSize(7);
        assertThat(response.creneaux().get(0).statut()).isEqualTo(StatutCreneauOccupation.INDISPONIBLE_HORS_OUVERTURE);
        assertThat(response.creneaux().get(0).heureDebut()).isEqualTo(LocalTime.of(0, 0));
        assertThat(response.creneaux().get(0).heureFin()).isEqualTo(LocalTime.of(8, 0));

        assertThat(response.creneaux().get(1).statut()).isEqualTo(StatutCreneauOccupation.LIBRE);
        assertThat(response.creneaux().get(1).heureDebut()).isEqualTo(LocalTime.of(8, 0));
        assertThat(response.creneaux().get(1).heureFin()).isEqualTo(LocalTime.of(10, 0));

        assertThat(response.creneaux().get(2).statut()).isEqualTo(StatutCreneauOccupation.OCCUPE);
        assertThat(response.creneaux().get(2).heureDebut()).isEqualTo(LocalTime.of(10, 0));
        assertThat(response.creneaux().get(2).heureFin()).isEqualTo(LocalTime.of(12, 0));

        assertThat(response.creneaux().get(3).statut()).isEqualTo(StatutCreneauOccupation.LIBRE);
        assertThat(response.creneaux().get(4).statut()).isEqualTo(StatutCreneauOccupation.OCCUPE);
        assertThat(response.creneaux().get(5).statut()).isEqualTo(StatutCreneauOccupation.LIBRE);
        assertThat(response.creneaux().get(5).heureFin()).isEqualTo(LocalTime.of(22, 0));

        assertThat(response.creneaux().get(6).statut()).isEqualTo(StatutCreneauOccupation.INDISPONIBLE_HORS_OUVERTURE);
        assertThat(response.creneaux().get(6).heureDebut()).isEqualTo(LocalTime.of(22, 0));
        assertThat(response.creneaux().get(6).heureFin()).isEqualTo(LocalTime.of(23, 59));
    }

    @Test
    void calculerOccupation_journeeSansReservation_retourneToutePlageOuverteLibre() {
        LocalDate date = LocalDate.of(2026, 12, 11);
        when(salleService.trouverDetailsActifs(1L)).thenReturn(salle);
        when(parametresService.getParametres()).thenReturn(parametres);
        when(reservationRepository.findBySalleIdAndDateAndStatutNotOrderByHeureDebutAsc(
                1L, date, StatutReservation.ANNULEE))
                .thenReturn(List.of());

        OccupationSalleResponse response = occupationSalleService.calculerOccupation(1L, date);

        assertThat(response.creneaux()).hasSize(3);
        assertThat(response.creneaux().get(0).statut()).isEqualTo(StatutCreneauOccupation.INDISPONIBLE_HORS_OUVERTURE);
        assertThat(response.creneaux().get(1).statut()).isEqualTo(StatutCreneauOccupation.LIBRE);
        assertThat(response.creneaux().get(1).heureDebut()).isEqualTo(LocalTime.of(8, 0));
        assertThat(response.creneaux().get(1).heureFin()).isEqualTo(LocalTime.of(22, 0));
        assertThat(response.creneaux().get(2).statut()).isEqualTo(StatutCreneauOccupation.INDISPONIBLE_HORS_OUVERTURE);
    }
}
