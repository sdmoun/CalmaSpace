package com.calmaspace.gestionsalles.repository;

import com.calmaspace.gestionsalles.model.Reservation;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Dépôt Spring Data JPA pour l'accès aux réservations.
 */
public interface ReservationRepository extends JpaRepository<Reservation, Long> {
}
