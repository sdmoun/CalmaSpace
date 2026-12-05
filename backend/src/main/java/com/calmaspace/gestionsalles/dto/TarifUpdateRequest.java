package com.calmaspace.gestionsalles.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record TarifUpdateRequest(
        @NotNull(message = "Le tarif horaire est obligatoire")
        @DecimalMin(value = "0.000", inclusive = false, message = "Le tarif horaire doit être strictement positif")
        @Digits(integer = 7, fraction = 3, message = "Le tarif horaire accepte au maximum 3 décimales")
        BigDecimal tarifHoraire,

        @NotNull(message = "Le tarif journalier est obligatoire")
        @DecimalMin(value = "0.000", inclusive = false, message = "Le tarif journalier doit être strictement positif")
        @Digits(integer = 7, fraction = 3, message = "Le tarif journalier accepte au maximum 3 décimales")
        BigDecimal tarifJournalier
) {
}
