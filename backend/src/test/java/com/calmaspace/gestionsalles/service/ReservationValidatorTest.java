package com.calmaspace.gestionsalles.service;

import org.junit.jupiter.api.Test;

import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReservationValidatorTest {

    private final ReservationValidator validator = new ReservationValidator(120);

    @Test
    void validerCreneau_accepteDureeInferieureAuMaximum() {
        assertThatCode(() -> validator.validerCreneau(LocalTime.of(9, 0), LocalTime.of(10, 30)))
                .doesNotThrowAnyException();
    }

    @Test
    void validerCreneau_accepteDureeEgaleAuMaximum() {
        assertThatCode(() -> validator.validerCreneau(LocalTime.of(9, 0), LocalTime.of(11, 0)))
                .doesNotThrowAnyException();
    }

    @Test
    void validerCreneau_refuseDureeSuperieureAuMaximumAvecLimiteDansMessage() {
        assertThatThrownBy(() -> validator.validerCreneau(LocalTime.of(9, 0), LocalTime.of(11, 1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("2 h");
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
}
