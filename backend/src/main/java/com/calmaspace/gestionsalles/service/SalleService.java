package com.calmaspace.gestionsalles.service;

import com.calmaspace.gestionsalles.dto.SalleRequest;
import com.calmaspace.gestionsalles.dto.ReservationSalleResponse;
import com.calmaspace.gestionsalles.exception.NomSalleDejaUtiliseException;
import com.calmaspace.gestionsalles.exception.SalleIntrouvableException;
import com.calmaspace.gestionsalles.model.Salle;
import com.calmaspace.gestionsalles.model.StatutReservation;
import com.calmaspace.gestionsalles.model.TypeSalle;
import com.calmaspace.gestionsalles.repository.SalleRepository;
import com.calmaspace.gestionsalles.repository.ReservationRepository;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.text.Collator;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Service métier dédié à la gestion des salles.
 */
@Service
public class SalleService {

    private final SalleRepository salleRepository;
    private final ReservationRepository reservationRepository;

    public SalleService(SalleRepository salleRepository) {
        this.salleRepository = salleRepository;
        this.reservationRepository = null;
    }

    @Autowired
    public SalleService(SalleRepository salleRepository, ReservationRepository reservationRepository) {
        this.salleRepository = salleRepository;
        this.reservationRepository = reservationRepository;
    }

    /**
     * Récupère toutes les salles triées par nom avec leurs caractéristiques.
     */
    @Transactional(readOnly = true)
    public List<Salle> listerToutes() {
        return salleRepository.findAllByOrderByNomAsc();
    }

    /**
     * Recherche les salles actives disponibles pour une date, un créneau et un nombre de personnes,
     * avec filtrage optionnel par type de salle et/ou par équipements.
     */
    @Transactional(readOnly = true)
    public List<Salle> rechercherDisponibles(
            LocalDate date,
            LocalTime heureDebut,
            LocalTime heureFin,
            int personnes,
            TypeSalle type,
            List<String> equipements
    ) {
        if (date == null || heureDebut == null || heureFin == null) {
            throw new IllegalArgumentException("La date et le créneau horaire sont obligatoires");
        }
        if (!heureDebut.isBefore(heureFin)) {
            throw new IllegalArgumentException("L'heure de début doit être antérieure à l'heure de fin");
        }
        if (personnes < 1) {
            throw new IllegalArgumentException("Le nombre de personnes doit être supérieur ou égal à 1");
        }

        List<Salle> candidates = salleRepository.findSallesDisponibles(
                date, heureDebut, heureFin, personnes, type
        );

        Set<String> filtresEquipements = normaliserEquipements(equipements);
        if (filtresEquipements.isEmpty()) {
            return candidates;
        }

        return candidates.stream()
                .filter(salle -> contientTousLesEquipements(salle, filtresEquipements))
                .toList();
    }

    /**
     * Retourne la liste triée des équipements disponibles dans les salles actives.
     */
    @Transactional(readOnly = true)
    public List<String> listerEquipementsDisponibles() {
        Collator frenchCollator = Collator.getInstance(Locale.FRENCH);
        frenchCollator.setStrength(Collator.SECONDARY);

        return salleRepository.findByActiveTrueOrderByNomAsc().stream()
                .flatMap(salle -> salle.getEquipements().stream())
                .map(String::trim)
                .filter(eq -> !eq.isEmpty())
                .distinct()
                .sorted(frenchCollator)
                .toList();
    }

    /**
     * Récupère une salle par son identifiant ou lève une exception 404.
     */
    @Transactional(readOnly = true)
    public Salle trouverParId(Long id) {
        return salleRepository.findById(id)
                .orElseThrow(() -> new SalleIntrouvableException("Salle introuvable"));
    }

    /**
     * Récupère une salle active pour sa consultation par un client.
     * Une salle désactivée est traitée comme inexistante pour ne pas révéler ses détails.
     */
    @Transactional(readOnly = true)
    public Salle trouverDetailsActifs(Long id) {
        return salleRepository.findByIdAndActiveTrue(id)
                .orElseThrow(() -> new SalleIntrouvableException("Salle introuvable"));
    }

    /**
     * Met à jour les caractéristiques d'une salle existante en vérifiant l'unicité du nom.
     */
    @Transactional
    public Salle modifier(Long id, SalleRequest request) {
        Salle salle = salleRepository.findById(id)
                .orElseThrow(() -> new SalleIntrouvableException("Salle introuvable"));

        String nomNettoye = request.nom().trim();
        if (salleRepository.existsByNomIgnoreCaseAndIdNot(nomNettoye, id)) {
            throw new NomSalleDejaUtiliseException("Une salle porte déjà ce nom");
        }

        salle.setNom(nomNettoye);
        salle.setType(request.type());
        salle.setCapacite(request.capacite());
        salle.setEquipements(new LinkedHashSet<>(request.equipements()));

        return salleRepository.save(salle);
    }

    @Transactional(readOnly = true)
    public List<ReservationSalleResponse> reservationsFuturesConfirmees(Long salleId) {
        if (!salleRepository.existsById(salleId)) {
            throw new SalleIntrouvableException("Salle introuvable");
        }
        LocalDateTime maintenant = LocalDateTime.now();
        return reservationRepository.findBySalleIdAndStatutAndDateGreaterThanEqualOrderByDateAscHeureDebutAsc(
                        salleId, StatutReservation.CONFIRMEE, maintenant.toLocalDate()).stream()
                .filter(reservation -> reservation.getDate().atTime(reservation.getHeureDebut()).isAfter(maintenant))
                .map(ReservationSalleResponse::from)
                .toList();
    }

    @Transactional
    public Salle changerStatut(Long salleId, boolean active) {
        Salle salle = salleRepository.findById(salleId)
                .orElseThrow(() -> new SalleIntrouvableException("Salle introuvable"));
        salle.setActive(active);
        return salleRepository.save(salle);
    }

    private Set<String> normaliserEquipements(List<String> equipements) {
        if (equipements == null || equipements.isEmpty()) {
            return Set.of();
        }
        return equipements.stream()
                .filter(eq -> eq != null && !eq.trim().isEmpty())
                .map(eq -> eq.trim().toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());
    }

    private boolean contientTousLesEquipements(Salle salle, Set<String> filtresEquipements) {
        if (salle.getEquipements() == null || salle.getEquipements().isEmpty()) {
            return false;
        }
        Set<String> equipementsSalle = salle.getEquipements().stream()
                .filter(eq -> eq != null && !eq.trim().isEmpty())
                .map(eq -> eq.trim().toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());
        return equipementsSalle.containsAll(filtresEquipements);
    }
}
