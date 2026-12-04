package com.calmaspace.gestionsalles.dto;

public record ChangeSalleStatusRequest(boolean active, boolean confirmerReservationsFutures) {
}
