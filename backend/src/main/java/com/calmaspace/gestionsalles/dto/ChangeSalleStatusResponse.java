package com.calmaspace.gestionsalles.dto;

import java.util.List;

public record ChangeSalleStatusResponse(boolean active, boolean confirmationRequired,
                                       List<ReservationSalleResponse> reservationsFutures) {
}
