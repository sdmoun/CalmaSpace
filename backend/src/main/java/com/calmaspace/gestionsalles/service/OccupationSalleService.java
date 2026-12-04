package com.calmaspace.gestionsalles.service;

import com.calmaspace.gestionsalles.dto.CreneauOccupationResponse;
import com.calmaspace.gestionsalles.dto.CreneauOccupationResponse.StatutCreneauOccupation;
import com.calmaspace.gestionsalles.dto.OccupationSalleResponse;
import com.calmaspace.gestionsalles.model.Parametres;
import com.calmaspace.gestionsalles.model.Reservation;
import com.calmaspace.gestionsalles.model.Salle;
import com.calmaspace.gestionsalles.model.StatutReservation;
import com.calmaspace.gestionsalles.repository.ReservationRepository;
import com.calmaspace.gestionsalles.repository.SalleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Calcule l'occupation journalière d'une salle (libre, occupé, hors ouverture)
 * sans exposer aucune information personnelle des autres clients (US4.4).
 */
@Service
@RequiredArgsConstructor
public class OccupationSalleService {

    private static final LocalTime FIN_JOURNEE = LocalTime.of(23, 59);

    private final SalleService salleService;
    private final SalleRepository salleRepository;
    private final ReservationRepository reservationRepository;
    private final ParametresService parametresService;

    @Transactional(readOnly = true)
    public List<Salle> listerSallesActives() {
        return salleRepository.findByActiveTrueOrderByNomAsc();
    }

    @Transactional(readOnly = true)
    public OccupationSalleResponse calculerOccupation(Long salleId, LocalDate date) {
        if (date == null) {
            throw new IllegalArgumentException("La date est obligatoire.");
        }

        Salle salle = salleService.trouverDetailsActifs(salleId);
        Parametres params = parametresService.getParametres();
        LocalTime ouverture = params.getHeureOuverture();
        LocalTime fermeture = params.getHeureFermeture();

        List<Reservation> reservations = reservationRepository
                .findBySalleIdAndDateAndStatutNotOrderByHeureDebutAsc(
                        salleId, date, StatutReservation.ANNULEE
                );

        List<CreneauOccupationResponse> creneaux = decouperJournee(ouverture, fermeture, reservations);

        return new OccupationSalleResponse(
                salle.getId(),
                salle.getNom(),
                date,
                ouverture,
                fermeture,
                creneaux
        );
    }

    private List<CreneauOccupationResponse> decouperJournee(
            LocalTime ouverture,
            LocalTime fermeture,
            List<Reservation> reservations
    ) {
        List<CreneauOccupationResponse> creneaux = new ArrayList<>();

        if (ouverture.isAfter(LocalTime.MIDNIGHT)) {
            creneaux.add(new CreneauOccupationResponse(
                    LocalTime.MIDNIGHT, ouverture, StatutCreneauOccupation.INDISPONIBLE_HORS_OUVERTURE
            ));
        }

        LocalTime curseur = ouverture;
        for (Reservation reservation : reservations) {
            LocalTime debut = reservation.getHeureDebut().isBefore(ouverture) ? ouverture : reservation.getHeureDebut();
            LocalTime fin = reservation.getHeureFin().isAfter(fermeture) ? fermeture : reservation.getHeureFin();

            if (!fin.isAfter(debut)) {
                continue;
            }

            if (debut.isAfter(curseur)) {
                creneaux.add(new CreneauOccupationResponse(curseur, debut, StatutCreneauOccupation.LIBRE));
            }

            LocalTime occupeDebut = debut.isBefore(curseur) ? curseur : debut;
            if (fin.isAfter(occupeDebut)) {
                ajouterOuFusionnerOccupe(creneaux, occupeDebut, fin);
                curseur = fin;
            }
        }

        if (curseur.isBefore(fermeture)) {
            creneaux.add(new CreneauOccupationResponse(curseur, fermeture, StatutCreneauOccupation.LIBRE));
        }

        if (fermeture.isBefore(FIN_JOURNEE)) {
            creneaux.add(new CreneauOccupationResponse(
                    fermeture, FIN_JOURNEE, StatutCreneauOccupation.INDISPONIBLE_HORS_OUVERTURE
            ));
        }

        return creneaux;
    }

    private void ajouterOuFusionnerOccupe(
            List<CreneauOccupationResponse> creneaux,
            LocalTime debut,
            LocalTime fin
    ) {
        if (!creneaux.isEmpty()) {
            CreneauOccupationResponse dernier = creneaux.get(creneaux.size() - 1);
            if (dernier.statut() == StatutCreneauOccupation.OCCUPE && dernier.heureFin().equals(debut)) {
                creneaux.set(
                        creneaux.size() - 1,
                        new CreneauOccupationResponse(dernier.heureDebut(), fin, StatutCreneauOccupation.OCCUPE)
                );
                return;
            }
        }
        creneaux.add(new CreneauOccupationResponse(debut, fin, StatutCreneauOccupation.OCCUPE));
    }
}
