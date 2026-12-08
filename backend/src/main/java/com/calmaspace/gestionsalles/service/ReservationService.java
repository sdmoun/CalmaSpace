package com.calmaspace.gestionsalles.service;

import com.calmaspace.gestionsalles.dto.AgentReservationRequest;
import com.calmaspace.gestionsalles.dto.ClientReservationItemResponse;
import com.calmaspace.gestionsalles.dto.ClientReservationsResponse;
import com.calmaspace.gestionsalles.dto.EstimationPrixResponse;
import com.calmaspace.gestionsalles.dto.PlanningReservationResponse;
import com.calmaspace.gestionsalles.dto.ReservationRequest;
import com.calmaspace.gestionsalles.exception.CreneauIndisponibleException;
import com.calmaspace.gestionsalles.exception.SalleIntrouvableException;
import com.calmaspace.gestionsalles.exception.SalleSansTarifException;
import com.calmaspace.gestionsalles.exception.TarifIntrouvableException;
import com.calmaspace.gestionsalles.model.NatureReservation;
import com.calmaspace.gestionsalles.model.Reservation;
import com.calmaspace.gestionsalles.model.Role;
import com.calmaspace.gestionsalles.model.Salle;
import com.calmaspace.gestionsalles.model.StatutReservation;
import com.calmaspace.gestionsalles.model.TarifSalle;
import com.calmaspace.gestionsalles.model.User;
import com.calmaspace.gestionsalles.repository.ReservationRepository;
import com.calmaspace.gestionsalles.repository.SalleRepository;
import com.calmaspace.gestionsalles.repository.TarifSalleRepository;
import com.calmaspace.gestionsalles.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Service métier pour la gestion des réservations (US5.5 & US5.6).
 */
@Service
@RequiredArgsConstructor
public class ReservationService {

    private static final Comparator<Reservation> COMPARATEUR_CHRONOLOGIQUE =
            Comparator.comparing(Reservation::getDate)
                    .thenComparing(Reservation::getHeureDebut)
                    .thenComparing(Reservation::getId, Comparator.nullsLast(Comparator.naturalOrder()));

    private final ReservationRepository reservationRepository;
    private final UserRepository userRepository;
    private final SalleRepository salleRepository;
    private final TarifSalleRepository tarifSalleRepository;
    private final ReservationValidator reservationValidator;
    private final ParametresService parametresService;

    /**
     * Retourne les réservations du client authentifié séparées en « à venir » (tri croissant)
     * et « passées » (tri décroissant).
     */
    @Transactional(readOnly = true)
    public ClientReservationsResponse getMesReservations(String userEmail) {
        return getMesReservations(userEmail, LocalDateTime.now());
    }

    @Transactional(readOnly = true)
    public ClientReservationsResponse getMesReservations(String userEmail, LocalDateTime maintenant) {
        User client = trouverUtilisateurParEmail(userEmail);
        List<Reservation> reservations = reservationRepository.findByClientIdWithSalle(client.getId());

        List<Reservation> aVenir = new ArrayList<>();
        List<Reservation> passees = new ArrayList<>();

        for (Reservation reservation : reservations) {
            // Une réservation est considérée passée uniquement lorsque son créneau de fin est dépassé
            LocalDateTime finReservation = LocalDateTime.of(reservation.getDate(), reservation.getHeureFin());
            if (finReservation.isBefore(maintenant)) {
                passees.add(reservation);
            } else {
                aVenir.add(reservation);
            }
        }

        aVenir.sort(COMPARATEUR_CHRONOLOGIQUE);
        passees.sort(COMPARATEUR_CHRONOLOGIQUE.reversed());

        return new ClientReservationsResponse(
                aVenir.stream().map(this::toItemResponse).toList(),
                passees.stream().map(this::toItemResponse).toList()
        );
    }

    /**
     * Crée une réservation pour le client authentifié après validation du créneau.
     */
    @Transactional
    public ClientReservationItemResponse creerReservationClient(String clientEmail, ReservationRequest request) {
        User client = trouverUtilisateurParEmail(clientEmail);
        // Un client ne peut pas réserver un créneau déjà commencé ou passé (l'agent, lui, le peut :
        // il peut avoir besoin de régulariser une réservation faite sur place).
        validerReservationDansLeFutur(request.date(), request.heureDebut(), LocalDateTime.now());
        return creerReservation(
                client,
                request.salleId(),
                request.date(),
                request.heureDebut(),
                request.heureFin(),
                request.nombrePersonnes(),
                request.nature(),
                StatutReservation.EN_ATTENTE
        );
    }

    /**
     * Modifie une réservation appartenant au client authentifié après validation du créneau.
     */
    @Transactional
    public ClientReservationItemResponse modifierReservationClient(
            Long reservationId,
            String clientEmail,
            ReservationRequest request
    ) {
        User client = trouverUtilisateurParEmail(clientEmail);
        Reservation reservation = trouverReservation(reservationId);
        if (!reservation.getClient().getId().equals(client.getId())) {
            throw new AccessDeniedException("Vous ne pouvez pas modifier la réservation d'un autre client.");
        }
        // US5.9 CA5 : seules les réservations à venir et non payées sont modifiables par le client
        verifierEncoreModifiable(reservation, LocalDateTime.now());
        // Le nouveau créneau demandé doit, lui aussi, être dans le futur (on ne déplace pas une
        // réservation vers une date ou une heure déjà passée).
        validerReservationDansLeFutur(request.date(), request.heureDebut(), LocalDateTime.now());
        return modifierReservation(
                reservation,
                client,
                request.salleId(),
                request.date(),
                request.heureDebut(),
                request.heureFin(),
                request.nombrePersonnes(),
                request.nature()
        );
    }

    /**
     * Annule une réservation appartenant au client authentifié, à condition qu'elle ne soit pas
     * déjà payée, déjà commencée/passée, ou déjà annulée (même règle que pour la modification).
     */
    @Transactional
    public ClientReservationItemResponse annulerReservationClient(Long reservationId, String clientEmail) {
        User client = trouverUtilisateurParEmail(clientEmail);
        Reservation reservation = trouverReservation(reservationId);
        if (!reservation.getClient().getId().equals(client.getId())) {
            throw new AccessDeniedException("Vous ne pouvez pas annuler la réservation d'un autre client.");
        }
        if (reservation.getStatut() == StatutReservation.ANNULEE) {
            throw new IllegalArgumentException("Cette réservation est déjà annulée.");
        }
        verifierEncoreModifiable(reservation, LocalDateTime.now(), "annulée");
        reservation.setStatut(StatutReservation.ANNULEE);
        return toItemResponse(reservationRepository.save(reservation));
    }

    /**
     * US5.9 CA5 (client) et US5.10 (agent de suivi / gérant) : on ne peut plus modifier une
     * réservation déjà payée (le prix changerait après le paiement) ni une réservation déjà
     * commencée ou passée. {@code maintenant} est passé en paramètre (et non lu ici) pour pouvoir
     * tester la règle avec une heure fixe.
     */
    void verifierEncoreModifiable(Reservation reservation, LocalDateTime maintenant) {
        verifierEncoreModifiable(reservation, maintenant, "modifiée");
    }

    /**
     * Même règle, réutilisée pour l'annulation ({@code action} accorde le message au féminin
     * singulier : « modifiée » ou « annulée »).
     */
    private void verifierEncoreModifiable(Reservation reservation, LocalDateTime maintenant, String action) {
        if (reservation.isPayee()) {
            throw new IllegalArgumentException(
                    "Cette réservation est déjà payée : elle ne peut plus être " + action + ".");
        }
        LocalDateTime debut = LocalDateTime.of(reservation.getDate(), reservation.getHeureDebut());
        if (!debut.isAfter(maintenant)) {
            throw new IllegalArgumentException(
                    "Cette réservation a déjà commencé ou est passée : elle ne peut plus être " + action + ".");
        }
    }

    /**
     * Un client ne peut pas réserver (ni déplacer une réservation vers) un créneau déjà commencé
     * ou déjà passé. {@code maintenant} est passé en paramètre pour pouvoir tester la règle avec
     * une heure fixe.
     */
    void validerReservationDansLeFutur(LocalDate date, LocalTime heureDebut, LocalDateTime maintenant) {
        LocalDateTime debut = LocalDateTime.of(date, heureDebut);
        if (!debut.isAfter(maintenant)) {
            throw new IllegalArgumentException(
                    "Impossible de réserver un créneau déjà commencé ou passé.");
        }
    }

    /**
     * Crée une réservation saisie par un agent de suivi (CA3 : même validation métier).
     */
    @Transactional
    public ClientReservationItemResponse creerReservationParAgent(AgentReservationRequest request) {
        User client = trouverClientParEmail(request.clientEmail().trim());
        return creerReservation(
                client,
                request.salleId(),
                request.date(),
                request.heureDebut(),
                request.heureFin(),
                request.nombrePersonnes(),
                request.nature(),
                StatutReservation.CONFIRMEE
        );
    }

    /**
     * Modifie une réservation via l'agent de suivi (CA3 : même validation métier).
     */
    @Transactional
    public ClientReservationItemResponse modifierReservationParAgent(
            Long reservationId,
            AgentReservationRequest request
    ) {
        User client = trouverClientParEmail(request.clientEmail().trim());
        Reservation reservation = trouverReservation(reservationId);
        // Même règle que pour le client : ni payée, ni commencée/passée
        verifierEncoreModifiable(reservation, LocalDateTime.now());
        return modifierReservation(
                reservation,
                client,
                request.salleId(),
                request.date(),
                request.heureDebut(),
                request.heureFin(),
                request.nombrePersonnes(),
                request.nature()
        );
    }

    private ClientReservationItemResponse creerReservation(
            User client,
            Long salleId,
            LocalDate date,
            LocalTime heureDebut,
            LocalTime heureFin,
            int nombrePersonnes,
            NatureReservation nature,
            StatutReservation statut
    ) {
        reservationValidator.validerCreneau(heureDebut, heureFin);
        Salle salle = trouverSalleActive(salleId);
        // Le type de salle doit correspondre au type de réservation (ex. pas de formation dans un box)
        reservationValidator.validerTypeSalle(nature, salle);
        // US5.4 : la salle doit être assez grande pour le groupe (contrôle côté serveur, pas seulement UI)
        reservationValidator.validerNombrePersonnes(nombrePersonnes, salle);
        verifierDisponibiliteCreneau(salle, date, heureDebut, heureFin, null);
        // US6.1 CA3 : pas de réservation sans tarif configuré pour ce type de salle
        TarifSalle tarif = trouverTarifPourReservation(salle);

        Reservation reservation = new Reservation(
                salle,
                client,
                date,
                heureDebut,
                heureFin,
                nombrePersonnes,
                statut,
                nature,
                false
        );
        appliquerTarifEnVigueur(reservation, tarif, heureDebut, heureFin);
        return toItemResponse(reservationRepository.save(reservation));
    }

    private ClientReservationItemResponse modifierReservation(
            Reservation reservation,
            User client,
            Long salleId,
            LocalDate date,
            LocalTime heureDebut,
            LocalTime heureFin,
            int nombrePersonnes,
            NatureReservation nature
    ) {
        reservationValidator.validerCreneau(heureDebut, heureFin);
        Salle salle = trouverSalleActive(salleId);
        reservationValidator.validerTypeSalle(nature, salle);
        reservationValidator.validerNombrePersonnes(nombrePersonnes, salle);
        verifierDisponibiliteCreneau(salle, date, heureDebut, heureFin, reservation.getId());
        // US6.1 CA3/CA4 : une modification recalcule et re-copie le tarif en vigueur AU MOMENT
        // de la modification (ce n'est pas la réservation d'origine qu'on protège ici, puisqu'elle change).
        TarifSalle tarif = trouverTarifPourReservation(salle);

        reservation.setClient(client);
        reservation.setSalle(salle);
        reservation.setDate(date);
        reservation.setHeureDebut(heureDebut);
        reservation.setHeureFin(heureFin);
        reservation.setNombrePersonnes(nombrePersonnes);
        reservation.setNature(nature);
        appliquerTarifEnVigueur(reservation, tarif, heureDebut, heureFin);

        return toItemResponse(reservationRepository.save(reservation));
    }

    /**
     * US6.1 CA3 : une salle dont le type n'a aucun tarif configuré ne peut pas être réservée.
     */
    private TarifSalle trouverTarifPourReservation(Salle salle) {
        return tarifSalleRepository.findByTypeSalle(salle.getType())
                .orElseThrow(() -> new SalleSansTarifException(
                        "Cette salle ne peut pas être réservée : aucun tarif défini pour le type "
                                + salle.getType().getLibelle() + "."));
    }

    /**
     * US6.1 CA4 : copie les tarifs en vigueur et le prix calculé sur la réservation elle-même,
     * pour qu'une modification ultérieure des tarifs ne change jamais son prix.
     */
    private void appliquerTarifEnVigueur(Reservation reservation, TarifSalle tarif, LocalTime heureDebut, LocalTime heureFin) {
        reservation.setTarifHoraireApplique(tarif.getTarifHoraire());
        reservation.setTarifJournalierApplique(tarif.getTarifJournalier());
        reservation.setPrixTotal(CalculateurPrix.calculer(heureDebut, heureFin, tarif).prix());
    }

    /**
     * Planning d'une journée pour l'agent de suivi (US5.4 CA4) : toutes les réservations non
     * annulées du jour, triées par salle puis par heure de début, avec le nombre de participants.
     */
    @Transactional(readOnly = true)
    public List<PlanningReservationResponse> getPlanning(LocalDate date, Long salleId, Boolean payee) {
        return reservationRepository.findPlanningDuJour(date, salleId, payee).stream()
                .map(this::toPlanningResponse)
                .toList();
    }

    /**
     * Confirme une réservation en attente (action de l'agent de suivi ou du gérant).
     */
    @Transactional
    public PlanningReservationResponse confirmerReservation(Long reservationId) {
        Reservation reservation = trouverReservation(reservationId);
        if (reservation.getStatut() == StatutReservation.ANNULEE) {
            throw new IllegalArgumentException("Une réservation annulée ne peut pas être confirmée.");
        }
        reservation.setStatut(StatutReservation.CONFIRMEE);
        return toPlanningResponse(reservationRepository.save(reservation));
    }

    private PlanningReservationResponse toPlanningResponse(Reservation reservation) {
        NatureReservation nature = reservation.getNature() != null
                ? reservation.getNature()
                : NatureReservation.REVISION_PERSONNELLE;
        StatutReservation statut = reservation.getStatut() != null
                ? reservation.getStatut()
                : StatutReservation.CONFIRMEE;
        User client = reservation.getClient();
        String nomClient = ((client.getPrenom() != null ? client.getPrenom() : "") + " "
                + (client.getNom() != null ? client.getNom() : "")).trim();
        return new PlanningReservationResponse(
                reservation.getId(),
                reservation.getSalle().getId(),
                reservation.getSalle().getNom(),
                reservation.getSalle().getCapacite(),
                reservation.getDate(),
                reservation.getHeureDebut(),
                reservation.getHeureFin(),
                nature.name(),
                nature.getLibelle(),
                reservation.getNombrePersonnes(),
                nomClient.isEmpty() ? client.getEmail() : nomClient,
                client.getEmail(),
                reservation.getSalle().getType().getLibelle(),
                reservation.isPayee(),
                reservation.getTarifHoraireApplique(),
                reservation.getTarifJournalierApplique(),
                statut.name(),
                libelleStatutPlanning(statut)
        );
    }

    private String libelleStatutPlanning(StatutReservation statut) {
        return switch (statut) {
            case EN_ATTENTE -> "En attente";
            case CONFIRMEE -> "Confirmée";
            case ANNULEE -> "Annulée";
        };
    }

    /**
     * Client désigné par l'agent (saisie ou modification). Un email inconnu est une erreur de saisie :
     * on renvoie 400 avec un message clair, et surtout PAS 401 (UsernameNotFoundException), que le
     * frontend interprète comme une session expirée et qui renverrait l'agent à la page de connexion.
     */
    private User trouverClientParEmail(String email) {
        User client = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Aucun client ne correspond à l'email « " + email + " ». Vérifiez l'adresse saisie."));
        if (client.getRole() != Role.CLIENT) {
            throw new IllegalArgumentException(
                    "Le compte « " + email + " » n'est pas un compte client : une réservation doit être faite pour un client.");
        }
        return client;
    }

    private User trouverUtilisateurParEmail(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new UsernameNotFoundException("Utilisateur introuvable"));
    }

    /**
     * Verrouille la ligne de la salle (SELECT ... FOR UPDATE) avant de vérifier sa disponibilité :
     * tant que la transaction courante ne valide ou n'annule pas, aucune autre création/modification
     * de réservation sur cette même salle ne peut avancer (US5.3 CA3).
     */
    private Salle trouverSalleActive(Long salleId) {
        Salle salle = salleRepository.findByIdForUpdate(salleId)
                .orElseThrow(() -> new SalleIntrouvableException("Salle introuvable"));
        if (!salle.isActive()) {
            throw new SalleIntrouvableException("Cette salle est désactivée");
        }
        return salle;
    }

    private Reservation trouverReservation(Long reservationId) {
        return reservationRepository.findById(reservationId)
                .orElseThrow(() -> new IllegalArgumentException("Réservation introuvable"));
    }

    private void verifierDisponibiliteCreneau(
            Salle salle,
            LocalDate date,
            LocalTime heureDebut,
            LocalTime heureFin,
            Long excludeId
    ) {
        long battementMinutes = parametresService.getParametres().getBattementMinutes();
        LocalTime heureDebutElargie = ReservationRules.soustraireSansPasserAvantMinuit(heureDebut, battementMinutes);
        LocalTime heureFinElargie = ReservationRules.ajouterSansDepasserMinuit(heureFin, battementMinutes);

        List<Reservation> conflits = reservationRepository.findConflits(
                salle.getId(), date, heureDebutElargie, heureFinElargie, excludeId);

        if (!conflits.isEmpty()) {
            Reservation conflit = conflits.get(0);
            throw new CreneauIndisponibleException(messageConflit(salle, conflit, battementMinutes));
        }
    }

    private String messageConflit(Salle salle, Reservation conflit, long battementMinutes) {
        DateTimeFormatter formatHeure = DateTimeFormatter.ofPattern("HH:mm");
        LocalTime finDisponibilite = ReservationRules.ajouterSansDepasserMinuit(conflit.getHeureFin(), battementMinutes);
        return "La salle " + salle.getNom() + " est déjà réservée de "
                + conflit.getHeureDebut().format(formatHeure) + " à " + conflit.getHeureFin().format(formatHeure)
                + " (battement de " + battementMinutes + " min inclus : indisponible jusqu'à "
                + finDisponibilite.format(formatHeure) + ").";
    }

    /**
     * US6.2 : prix d'une réservation AVANT sa confirmation, avec le détail du calcul.
     * Même calcul que pour une réservation enregistrée et pour le paiement (CA4).
     * Aucune réservation n'est créée ni verrouillée : simple lecture.
     */
    @Transactional(readOnly = true)
    public EstimationPrixResponse estimerPrix(Long salleId, LocalTime heureDebut, LocalTime heureFin) {
        Salle salle = salleRepository.findById(salleId)
                .filter(Salle::isActive)
                .orElseThrow(() -> new SalleIntrouvableException("Salle introuvable ou désactivée"));
        // CA5 : sans tarif, on refuse clairement au lieu d'annoncer un faux « 0 DT »
        TarifSalle tarif = tarifSalleRepository.findByTypeSalle(salle.getType())
                .orElseThrow(() -> new TarifIntrouvableException(
                        "Aucun tarif n'est configuré pour les salles de type « " + salle.getType().getLibelle()
                                + " » : le prix ne peut pas être calculé. Contactez l'accueil."));
        CalculateurPrix.DetailPrix detail = CalculateurPrix.calculer(heureDebut, heureFin, tarif);
        return EstimationPrixResponse.from(salle.getId(), salle.getType().getLibelle(), detail);
    }

    /**
     * Prix d'une réservation enregistrée : US6.1 CA4, on renvoie le prix figé à la création/
     * modification (reservation.prixTotal) plutôt que de le recalculer avec le tarif actuel.
     * Repli sur l'ancien calcul pour les réservations antérieures à cette règle (sans prixTotal,
     * ex. données de démonstration créées directement en base).
     */
    private BigDecimal calculerPrix(Reservation reservation) {
        if (reservation.getPrixTotal() != null) {
            return reservation.getPrixTotal();
        }
        if (!reservation.getHeureFin().isAfter(reservation.getHeureDebut())) {
            return BigDecimal.ZERO;
        }
        return tarifSalleRepository.findByTypeSalle(reservation.getSalle().getType())
                .map(tarif -> CalculateurPrix.calculer(reservation.getHeureDebut(), reservation.getHeureFin(), tarif).prix())
                .orElse(BigDecimal.ZERO);
    }

    private ClientReservationItemResponse toItemResponse(Reservation reservation) {
        NatureReservation nature = reservation.getNature() != null
                ? reservation.getNature()
                : NatureReservation.REVISION_PERSONNELLE;
        return new ClientReservationItemResponse(
                reservation.getId(),
                reservation.getSalle().getId(),
                reservation.getSalle().getNom(),
                reservation.getSalle().getType().getLibelle(),
                reservation.getDate(),
                reservation.getHeureDebut(),
                reservation.getHeureFin(),
                nature.name(),
                nature.getLibelle(),
                reservation.getNombrePersonnes(),
                reservation.isPayee(),
                calculerPrix(reservation),
                reservation.getTarifHoraireApplique(),
                reservation.getTarifJournalierApplique(),
                reservation.getStatut().name(),
                reservation.getStatut().getLibelle()
        );
    }
}
