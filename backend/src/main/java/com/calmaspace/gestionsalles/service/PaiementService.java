package com.calmaspace.gestionsalles.service;

import com.calmaspace.gestionsalles.dto.EnregistrerPaiementRequest;
import com.calmaspace.gestionsalles.dto.PaiementAEffectuerResponse;
import com.calmaspace.gestionsalles.dto.RecuPaiementResponse;
import com.calmaspace.gestionsalles.exception.TarifIntrouvableException;
import com.calmaspace.gestionsalles.model.Reservation;
import com.calmaspace.gestionsalles.model.StatutReservation;
import com.calmaspace.gestionsalles.model.RecuPaiement;
import com.calmaspace.gestionsalles.model.TarifSalle;
import com.calmaspace.gestionsalles.repository.RecuPaiementRepository;
import com.calmaspace.gestionsalles.repository.ReservationRepository;
import com.calmaspace.gestionsalles.repository.TarifSalleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PaiementService {

    private final ReservationRepository reservationRepository;
    private final RecuPaiementRepository recuPaiementRepository;
    private final TarifSalleRepository tarifSalleRepository;

    @Transactional(readOnly = true)
    public List<PaiementAEffectuerResponse> reservationsImpayees() {
        return reservationRepository.findByPayeeFalseAndStatutOrderByDateAscHeureDebutAsc(StatutReservation.CONFIRMEE)
                .stream().map(this::toPaiementAEffectuer).toList();
    }

    private PaiementAEffectuerResponse toPaiementAEffectuer(Reservation reservation) {
        return new PaiementAEffectuerResponse(
                        reservation.getId(),
                        reservation.getClient().getPrenom() + " " + reservation.getClient().getNom(),
                        reservation.getClient().getEmail(), reservation.getSalle().getNom(), reservation.getDate(),
                        reservation.getHeureDebut(), reservation.getHeureFin(), calculerMontant(reservation)
                );
    }

    @Transactional
    public RecuPaiementResponse enregistrerPaiement(EnregistrerPaiementRequest request) {
        Reservation reservation = reservationRepository.findByIdForPayment(request.reservationId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Réservation introuvable"));
        if (reservation.getStatut() != StatutReservation.CONFIRMEE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Seules les réservations confirmées peuvent être payées");
        }
        if (reservation.isPayee() || recuPaiementRepository.findByReservationId(reservation.getId()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Un reçu a déjà été émis pour cette réservation");
        }

        BigDecimal montantAttendu = calculerMontant(reservation);
        if (request.montant().compareTo(montantAttendu) != 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Le montant saisi doit correspondre au prix de la réservation : "
                            + montantAttendu.toPlainString() + " TND");
        }

        LocalDateTime maintenant = LocalDateTime.now();
        String numero = "REC-" + maintenant.format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "-"
                + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);
        RecuPaiement recu = new RecuPaiement(numero, maintenant, reservation,
                montantAttendu, request.modePaiement());
        reservation.setPayee(true);
        reservationRepository.save(reservation);
        return RecuPaiementResponse.from(recuPaiementRepository.save(recu));
    }

    @Transactional(readOnly = true)
    public List<RecuPaiementResponse> listerRecus() {
        return recuPaiementRepository.findAllByOrderByDateEmissionDescIdDesc().stream()
                .map(RecuPaiementResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public RecuPaiementResponse trouverRecu(Long id) {
        return recuPaiementRepository.findById(id).map(RecuPaiementResponse::from)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Reçu introuvable"));
    }

    /**
     * US6.1 CA4 : le montant dû est celui figé sur la réservation (prixTotal) à sa création/
     * modification, jamais recalculé avec le tarif courant. Repli sur l'ancien calcul pour les
     * réservations antérieures à cette règle (sans prixTotal).
     */
    private BigDecimal calculerMontant(Reservation reservation) {
        if (reservation.getPrixTotal() != null) {
            return reservation.getPrixTotal();
        }
        long minutes = Duration.between(reservation.getHeureDebut(), reservation.getHeureFin()).toMinutes();
        if (minutes <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Durée de réservation invalide");
        }
        TarifSalle tarif = tarifSalleRepository.findByTypeSalle(reservation.getSalle().getType())
                .orElseThrow(() -> new TarifIntrouvableException("Aucun tarif configuré pour cette salle"));
        // US6.2 CA4 : même calcul que le prix affiché au client avant confirmation
        // (tarif horaire au prorata des minutes, plafonné au tarif journalier)
        return CalculateurPrix.calculer(reservation.getHeureDebut(), reservation.getHeureFin(), tarif).prix();
    }
}
