package com.calmaspace.gestionsalles.repository;

import com.calmaspace.gestionsalles.model.Reservation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Dépôt Spring Data JPA pour l'accès aux réservations.
 */
public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    /**
     * Charge toutes les réservations d'un client avec leur salle associée (évite les requêtes N+1).
     */
    @Query("SELECT r FROM Reservation r JOIN FETCH r.salle WHERE r.client.id = :clientId")
    List<Reservation> findByClientIdWithSalle(@Param("clientId") Long clientId);

    /**
     * Vérifie s'il existe déjà une réservation active (non annulée) chevauchant le créneau demandé.
     */
    @Query("""
            SELECT COUNT(r) > 0 FROM Reservation r
            WHERE r.salle.id = :salleId
              AND r.date = :date
              AND r.statut <> com.calmaspace.gestionsalles.model.StatutReservation.ANNULEE
              AND r.heureDebut < :heureFin
              AND r.heureFin > :heureDebut
              AND (:excludeId IS NULL OR r.id <> :excludeId)
            """)
    boolean existsChevauchement(
            @Param("salleId") Long salleId,
            @Param("date") LocalDate date,
            @Param("heureDebut") LocalTime heureDebut,
            @Param("heureFin") LocalTime heureFin,
            @Param("excludeId") Long excludeId
    );
}
