package com.calmaspace.gestionsalles.dto;

import java.util.List;

/**
 * Réponse de l'endpoint GET /api/reservations/me séparant les réservations à venir et passées (US5.6).
 */
public record ClientReservationsResponse(
        List<ClientReservationItemResponse> aVenir,
        List<ClientReservationItemResponse> passees
) {
}
