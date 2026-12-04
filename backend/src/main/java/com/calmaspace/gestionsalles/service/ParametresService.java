package com.calmaspace.gestionsalles.service;

import com.calmaspace.gestionsalles.dto.ParametresRequest;
import com.calmaspace.gestionsalles.dto.ParametresResponse;
import com.calmaspace.gestionsalles.exception.ParametresInvalidesException;
import com.calmaspace.gestionsalles.model.Parametres;
import com.calmaspace.gestionsalles.repository.ParametresRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalTime;
import java.util.Map;

/**
 * Gère la ligne unique de paramètres d'exploitation du centre (US5.1) : horaires d'ouverture,
 * durée maximale d'une réservation et temps de battement. Aucune valeur n'est mise en cache :
 * {@link #getParametres()} relit la base à chaque appel, pour que CA3 (application immédiate
 * des nouvelles valeurs) soit respecté sans redémarrage de l'application.
 */
@Service
public class ParametresService {

    private static final LocalTime OUVERTURE_PAR_DEFAUT = LocalTime.of(8, 0);
    private static final LocalTime FERMETURE_PAR_DEFAUT = LocalTime.of(22, 0);
    private static final int DUREE_MAX_PAR_DEFAUT = 120;
    private static final int BATTEMENT_PAR_DEFAUT = 15;

    private final ParametresRepository parametresRepository;

    public ParametresService(ParametresRepository parametresRepository) {
        this.parametresRepository = parametresRepository;
    }

    /** Crée la ligne de paramètres par défaut si elle n'existe pas encore (démarrage de l'application). */
    @Transactional
    public void initialiserParDefautSiVide() {
        if (parametresRepository.count() == 0) {
            parametresRepository.save(new Parametres(
                    OUVERTURE_PAR_DEFAUT, FERMETURE_PAR_DEFAUT, DUREE_MAX_PAR_DEFAUT, BATTEMENT_PAR_DEFAUT
            ));
        }
    }

    @Transactional(readOnly = true)
    public Parametres getParametres() {
        return parametresRepository.findById(Parametres.ID_UNIQUE)
                .orElseThrow(() -> new IllegalStateException("Les paramètres d'exploitation ne sont pas initialisés"));
    }

    @Transactional(readOnly = true)
    public ParametresResponse getParametresResponse() {
        return ParametresResponse.from(getParametres());
    }

    /**
     * Met à jour les paramètres après validation (CA2). Ne touche jamais aux réservations déjà
     * enregistrées : les nouvelles valeurs ne s'appliquent qu'aux réservations créées ou
     * modifiées après cet appel (CA3/CA4), car elles sont relues à la demande par
     * {@link ReservationValidator} et {@code ReservationService}, jamais recalculées pour
     * l'existant.
     */
    @Transactional
    public ParametresResponse modifierParametres(ParametresRequest request) {
        validerCoherence(request);

        Parametres parametres = getParametres();
        parametres.setHeureOuverture(request.heureOuverture());
        parametres.setHeureFermeture(request.heureFermeture());
        parametres.setDureeMaxMinutes(request.dureeMaxMinutes());
        parametres.setBattementMinutes(request.battementMinutes());
        return ParametresResponse.from(parametresRepository.save(parametres));
    }

    private void validerCoherence(ParametresRequest request) {
        if (!request.heureFermeture().isAfter(request.heureOuverture())) {
            throw new ParametresInvalidesException(Map.of(
                    "heureFermeture", "L'heure de fermeture doit être postérieure à l'heure d'ouverture."
            ));
        }
    }
}
