package com.calmaspace.gestionsalles.repository;

import com.calmaspace.gestionsalles.model.Reservation;
import com.calmaspace.gestionsalles.model.StatutReservation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Dépôt Spring Data JPA pour l'accès aux réservations.
 */
public interface ReservationRepository extends JpaRepository<Reservation, Long> {
    List<Reservation> findByClientIdOrderByDateDescHeureDebutDesc(Long clientId);

    List<Reservation> findBySalleIdAndStatutAndDateGreaterThanEqualOrderByDateAscHeureDebutAsc(
            Long salleId, StatutReservation statut, java.time.LocalDate date);
}
