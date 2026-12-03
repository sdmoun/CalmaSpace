package com.calmaspace.gestionsalles.dto;

import com.calmaspace.gestionsalles.model.ModePaiement;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record EnregistrerPaiementRequest(
        @NotNull Long reservationId,
        @NotNull @DecimalMin(value = "0.0", inclusive = false) BigDecimal montant,
        @NotNull ModePaiement modePaiement
) {
}
