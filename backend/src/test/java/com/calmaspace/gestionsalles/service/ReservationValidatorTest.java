package com.calmaspace.gestionsalles.service;

import com.calmaspace.gestionsalles.model.Parametres;
import com.calmaspace.gestionsalles.model.Salle;
import com.calmaspace.gestionsalles.model.TypeSalle;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalTime;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReservationValidatorTest {

    @Mock
    private ParametresService parametresService;

    private ReservationValidator validator;

    @BeforeEach
    void setUp() {
        validator = new ReservationValidator(parametresService);
    }

    private void avecParametres(LocalTime ouverture, LocalTime fermeture, int dureeMaxMinutes) {
        when(parametresService.getParametres())
                .thenReturn(new Parametres(ouverture, fermeture, dureeMaxMinutes, 15));
    }

    @Test
    void validerCreneau_accepteDureeInferieureAuMaximum() {
        avecParametres(LocalTime.of(8, 0), LocalTime.of(22, 0), 120);

        assertThatCode(() -> validator.validerCreneau(LocalTime.of(9, 0), LocalTime.of(10, 30)))
                .doesNotThrowAnyException();
    }

    @Test
    void validerCreneau_accepteDureeEgaleAuMaximum() {
        avecParametres(LocalTime.of(8, 0), LocalTime.of(22, 0), 120);

        assertThatCode(() -> validator.validerCreneau(LocalTime.of(9, 0), LocalTime.of(11, 0)))
                .doesNotThrowAnyException();
    }

    @Test
    void validerCreneau_refuseDureeSuperieureAuMaximumAvecLimiteDansMessage() {
        avecParametres(LocalTime.of(8, 0), LocalTime.of(22, 0), 120);

        assertThatThrownBy(() -> validator.validerCreneau(LocalTime.of(9, 0), LocalTime.of(11, 1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("2 h");
    }

    @Test
    void validerCreneau_dureeMaxZero_signifieAucuneLimite() {
        avecParametres(LocalTime.of(8, 0), LocalTime.of(22, 0), 0);

        assertThatCode(() -> validator.validerCreneau(LocalTime.of(8, 0), LocalTime.of(21, 0)))
                .doesNotThrowAnyException();
    }

    @Test
    void validerCreneau_refuseFinEgaleOuAnterieureAuDebut() {
        assertThatThrownBy(() -> validator.validerCreneau(LocalTime.of(10, 0), LocalTime.of(10, 0)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("postérieure");

        assertThatThrownBy(() -> validator.validerCreneau(LocalTime.of(14, 0), LocalTime.of(12, 0)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("postérieure");
    }

    @Test
    void validerCreneau_refuseDebutAvantOuverture() {
        avecParametres(LocalTime.of(8, 0), LocalTime.of(22, 0), 120);

        assertThatThrownBy(() -> validator.validerCreneau(LocalTime.of(7, 30), LocalTime.of(9, 0)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Hors des horaires d'ouverture")
                .hasMessageContaining("08:00")
                .hasMessageContaining("22:00");
    }

    @Test
    void validerCreneau_refuseFinApresFermeture() {
        avecParametres(LocalTime.of(8, 0), LocalTime.of(18, 0), 120);

        assertThatThrownBy(() -> validator.validerCreneau(LocalTime.of(17, 30), LocalTime.of(19, 0)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Hors des horaires d'ouverture")
                .hasMessageContaining("18:00");
    }

    @Test
    void validerCreneau_accepteCreneauExactementSurLesBornesOuverture() {
        avecParametres(LocalTime.of(8, 0), LocalTime.of(22, 0), 120);

        assertThatCode(() -> validator.validerCreneau(LocalTime.of(8, 0), LocalTime.of(9, 0)))
                .doesNotThrowAnyException();
        assertThatCode(() -> validator.validerCreneau(LocalTime.of(21, 0), LocalTime.of(22, 0)))
                .doesNotThrowAnyException();
    }

    // ---------- US5.4 : nombre de participants ----------

    private final Salle salleDe8 = new Salle("Salle Horizon", TypeSalle.SALLE_DE_REUNION, 8, Set.of());

    @Test
    void validerNombrePersonnes_accepteUnSeulParticipant() {
        assertThatCode(() -> validator.validerNombrePersonnes(1, salleDe8)).doesNotThrowAnyException();
    }

    @Test
    void validerNombrePersonnes_accepteNombreEgalALaCapacite() {
        // Cas limite : exactement la capacité -> accepté
        assertThatCode(() -> validator.validerNombrePersonnes(8, salleDe8)).doesNotThrowAnyException();
    }

    @Test
    void validerNombrePersonnes_refuseUnDeTropAvecLaCapaciteDansLeMessage() {
        // CA2 : capacité + 1 -> refusé, le message indique la capacité
        assertThatThrownBy(() -> validator.validerNombrePersonnes(9, salleDe8))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Le nombre de participants (9) dépasse la capacité de la salle Salle Horizon : 8 personnes maximum.");
    }

    @Test
    void validerNombrePersonnes_accordeLeMessageAuSingulierPourUneSalleDe1() {
        Salle box = new Salle("Box Alpha", TypeSalle.BOX_INDIVIDUEL, 1, Set.of());
        assertThatThrownBy(() -> validator.validerNombrePersonnes(2, box))
                .hasMessageEndingWith(": 1 personne maximum.");
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, -50})
    void validerNombrePersonnes_refuseZeroOuNegatif(int nombre) {
        // CA3 : au moins 1 participant
        assertThatThrownBy(() -> validator.validerNombrePersonnes(nombre, salleDe8))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(ReservationValidator.MESSAGE_NOMBRE_PERSONNES_INVALIDE);
    }
}
