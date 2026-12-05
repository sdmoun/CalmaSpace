package com.calmaspace.gestionsalles.service;

import com.calmaspace.gestionsalles.dto.LignePaiementClientResponse;
import com.calmaspace.gestionsalles.dto.MesPaiementsResponse;
import com.calmaspace.gestionsalles.dto.RecuPaiementResponse;
import com.calmaspace.gestionsalles.model.RecuPaiement;
import com.calmaspace.gestionsalles.model.Reservation;
import com.calmaspace.gestionsalles.model.StatutReservation;
import com.calmaspace.gestionsalles.model.User;
import com.calmaspace.gestionsalles.repository.RecuPaiementRepository;
import com.calmaspace.gestionsalles.repository.ReservationRepository;
import com.calmaspace.gestionsalles.repository.TarifSalleRepository;
import com.calmaspace.gestionsalles.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * US6.6 : historique des paiements du client connecté et accès à SES reçus.
 *
 * <p>Ne fait que LIRE les reçus créés par l'agent de paiement (PaiementService) :
 * le montant affiché pour un paiement est celui inscrit sur le reçu, donc celui réellement payé.
 */
@Service
@RequiredArgsConstructor
public class MesPaiementsService {

    private final UserRepository userRepository;
    private final RecuPaiementRepository recuPaiementRepository;
    private final ReservationRepository reservationRepository;
    private final TarifSalleRepository tarifSalleRepository;

    @Transactional(readOnly = true)
    public MesPaiementsResponse mesPaiements(String emailClient) {
        User client = trouverClient(emailClient);
        List<LignePaiementClientResponse> lignes = new ArrayList<>();
        List<Reservation> reservations = reservationRepository.findByClientIdWithSalle(client.getId()).stream()
                .filter(reservation -> reservation.getStatut() != StatutReservation.ANNULEE)
                .toList();
        List<RecuPaiement> recus = recuPaiementRepository
                .findByReservationClientIdOrderByDateEmissionDescIdDesc(client.getId());
        Set<Long> reservationsAvecRecu = recus.stream()
                .map(recu -> recu.getReservation().getId())
                .collect(Collectors.toSet());

        // CA6 : d'abord les réservations pas encore payées (les plus proches en premier), sans reçu
        reservations.stream()
                .filter(reservation -> !reservation.isPayee())
                .sorted(Comparator.comparing(Reservation::getDate).thenComparing(Reservation::getHeureDebut))
                .map(reservation -> ligneSansRecu(reservation, false))
                .forEach(lignes::add);

        // CA1 : puis les paiements effectués, du plus récent au plus ancien
        recus.stream().map(MesPaiementsService::lignePayee).forEach(lignes::add);

        // Réservations marquées payées mais SANS reçu (ex. données de démonstration du DataSeeder) :
        // on les montre quand même, pour qu'une réservation payée ne disparaisse jamais de la liste.
        List<LignePaiementClientResponse> payeesSansRecu = reservations.stream()
                .filter(Reservation::isPayee)
                .filter(reservation -> !reservationsAvecRecu.contains(reservation.getId()))
                .sorted(Comparator.comparing(Reservation::getDate).thenComparing(Reservation::getHeureDebut).reversed())
                .map(reservation -> ligneSansRecu(reservation, true))
                .toList();
        lignes.addAll(payeesSansRecu);

        // CA2 : total déjà payé = montants des reçus + prix des réservations payées sans reçu
        BigDecimal total = recus.stream()
                .map(RecuPaiement::getMontant)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        total = payeesSansRecu.stream()
                .map(LignePaiementClientResponse::montant)
                .filter(montant -> montant != null)
                .reduce(total, BigDecimal::add);

        return new MesPaiementsResponse(total, lignes);
    }

    /** CA3 : un reçu du client connecté. CA5 : le reçu d'un autre client est refusé (403). */
    @Transactional(readOnly = true)
    public RecuPaiementResponse recuDuClient(String emailClient, Long recuId) {
        return RecuPaiementResponse.from(trouverRecuDuClient(emailClient, recuId));
    }

    private RecuPaiement trouverRecuDuClient(String emailClient, Long recuId) {
        User client = trouverClient(emailClient);
        RecuPaiement recu = recuPaiementRepository.findById(recuId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Reçu introuvable"));
        if (!recu.getReservation().getClient().getId().equals(client.getId())) {
            throw new AccessDeniedException("Ce reçu ne vous appartient pas.");
        }
        return recu;
    }

    private User trouverClient(String email) {
        // Le client vient du jeton de connexion : il existe forcément, sauf compte supprimé entre-temps
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new AccessDeniedException("Compte introuvable."));
    }

    private static LignePaiementClientResponse lignePayee(RecuPaiement recu) {
        return new LignePaiementClientResponse(
                recu.getReservation().getId(),
                recu.getSalleNom(),
                recu.getDateReservation(),
                recu.getHeureDebut(),
                recu.getHeureFin(),
                recu.getMontant(),
                true,
                recu.getId(),
                recu.getNumero(),
                recu.getDateEmission(),
                recu.getModePaiement().getLibelle()
        );
    }

    /** Réservation sans reçu : non payée (CA6), ou payée sans reçu enregistré. */
    private LignePaiementClientResponse ligneSansRecu(Reservation reservation, boolean payee) {
        // US6.1 CA4 : prix figé sur la réservation (prixTotal), jamais recalculé avec le tarif
        // courant. Repli sur l'ancien calcul pour les réservations antérieures à cette règle.
        BigDecimal aPayer = reservation.getPrixTotal() != null
                ? reservation.getPrixTotal()
                : reservation.getHeureFin().isAfter(reservation.getHeureDebut())
                        ? tarifSalleRepository.findByTypeSalle(reservation.getSalle().getType())
                                .map(tarif -> CalculateurPrix.calculer(
                                        reservation.getHeureDebut(), reservation.getHeureFin(), tarif).prix())
                                .orElse(null)
                        : null;
        return new LignePaiementClientResponse(
                reservation.getId(),
                reservation.getSalle().getNom(),
                reservation.getDate(),
                reservation.getHeureDebut(),
                reservation.getHeureFin(),
                aPayer,
                payee,
                null,
                null,
                null,
                null
        );
    }
}
