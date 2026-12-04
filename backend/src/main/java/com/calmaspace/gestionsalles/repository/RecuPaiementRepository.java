package com.calmaspace.gestionsalles.repository;

import com.calmaspace.gestionsalles.model.RecuPaiement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RecuPaiementRepository extends JpaRepository<RecuPaiement, Long> {
    List<RecuPaiement> findAllByOrderByDateEmissionDescIdDesc();
    Optional<RecuPaiement> findByReservationId(Long reservationId);

    /** US6.6 : reçus d'un client, du plus récent au plus ancien. */
    List<RecuPaiement> findByReservationClientIdOrderByDateEmissionDescIdDesc(Long clientId);
}
