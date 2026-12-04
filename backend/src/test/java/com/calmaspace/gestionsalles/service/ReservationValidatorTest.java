package com.calmaspace.gestionsalles.service;

import com.calmaspace.gestionsalles.model.Parametres;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalTime;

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
}
