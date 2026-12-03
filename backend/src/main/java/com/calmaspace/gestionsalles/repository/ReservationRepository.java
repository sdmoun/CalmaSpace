package com.calmaspace.gestionsalles.repository;

import com.calmaspace.gestionsalles.model.Reservation;
import com.calmaspace.gestionsalles.model.StatutReservation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Lock;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;

/**
 * Dépôt Spring Data JPA pour l'accès aux réservations.
 */
public interface ReservationRepository extends JpaRepository<Reservation, Long> {
    List<Reservation> findByClientIdOrderByDateDescHeureDebutDesc(Long clientId);

    List<Reservation> findBySalleIdAndStatutAndDateGreaterThanEqualOrderByDateAscHeureDebutAsc(
            Long salleId, StatutReservation statut, java.time.LocalDate date);

    List<Reservation> findByPayeeFalseAndStatutOrderByDateAscHeureDebutAsc(StatutReservation statut);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Reservation r JOIN FETCH r.salle JOIN FETCH r.client WHERE r.id = :id")
    Optional<Reservation> findByIdForPayment(@Param("id") Long id);

    /**
     * Charge toutes les réservations d'un client avec leur salle associée (évite les requêtes N+1).
     */
    @Query("SELECT r FROM Reservation r JOIN FETCH r.salle WHERE r.client.id = :clientId")
    List<Reservation> findByClientIdWithSalle(@Param("clientId") Long clientId);

    /**
     * Retourne les réservations actives (non annulées) de la même salle et du même jour qui
     * chevauchent l'intervalle élargi [heureDebutElargie, heureFinElargie[, c'est-à-dire le
     * créneau demandé auquel le temps de battement a déjà été ajouté avant et après (US5.3).
     */
    @Query("""
            SELECT r FROM Reservation r
            WHERE r.salle.id = :salleId
              AND r.date = :date
              AND r.statut <> com.calmaspace.gestionsalles.model.StatutReservation.ANNULEE
              AND r.heureDebut < :heureFinElargie
              AND r.heureFin > :heureDebutElargie
              AND (:excludeId IS NULL OR r.id <> :excludeId)
            ORDER BY r.heureDebut
            """)
    List<Reservation> findConflits(
            @Param("salleId") Long salleId,
            @Param("date") LocalDate date,
            @Param("heureDebutElargie") LocalTime heureDebutElargie,
            @Param("heureFinElargie") LocalTime heureFinElargie,
            @Param("excludeId") Long excludeId
    );
}
