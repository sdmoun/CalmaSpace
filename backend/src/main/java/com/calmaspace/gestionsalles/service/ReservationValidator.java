package com.calmaspace.gestionsalles.service;

import com.calmaspace.gestionsalles.model.NatureReservation;
import com.calmaspace.gestionsalles.model.Parametres;
import com.calmaspace.gestionsalles.model.Salle;
import com.calmaspace.gestionsalles.model.TypeSalle;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Validateur unique des règles de créneau horaire d'une réservation (US5.5, étendu par US5.1).
 * Partagé par tous les parcours de création et modification (client et agent de suivi).
 *
 * <p>Les horaires d'ouverture et la durée maximale sont relus en base à chaque appel via
 * {@link ParametresService} (aucun cache) : une modification des paramètres par le gérant
 * s'applique donc immédiatement aux nouvelles réservations (US5.1 CA3), sans jamais affecter les
 * réservations déjà enregistrées (US5.1 CA4).
 */
@Component
public class ReservationValidator {

    /** Message commun au formulaire, à la validation du DTO et au service (US5.4 CA3). */
    public static final String MESSAGE_NOMBRE_PERSONNES_INVALIDE =
            "Le nombre de participants doit être un entier supérieur ou égal à 1.";

    private static final DateTimeFormatter FORMAT_HEURE = DateTimeFormatter.ofPattern("HH:mm");

    /**
     * Règle « le type de salle doit correspondre au type de réservation ».
     * Pour chaque type de réservation : les types de salle qui peuvent l'accueillir.
     *
     * <pre>
     *                         Box indiv.  Groupe  Réunion  Formation
     *  Révision personnelle      ✔          ✔        ✘        ✘
     *  Tâche personnelle         ✔          ✔        ✘        ✘
     *  Réunion                   ✘          ✔        ✔        ✘
     *  Formation de groupe       ✘          ✔        ✘        ✔
     * </pre>
     *
     * Fixée dans le code (décision de l'équipe). Pour la changer, modifier uniquement cette table.
     * EnumMap/EnumSet : des Map/Set optimisés pour des clés d'enum.
     */
    private static final Map<NatureReservation, Set<TypeSalle>> SALLES_AUTORISEES = new EnumMap<>(Map.of(
            NatureReservation.REVISION_PERSONNELLE, EnumSet.of(TypeSalle.BOX_INDIVIDUEL, TypeSalle.SALLE_DE_GROUPE),
            NatureReservation.TACHE_PERSONNELLE,    EnumSet.of(TypeSalle.BOX_INDIVIDUEL, TypeSalle.SALLE_DE_GROUPE),
            NatureReservation.REUNION,              EnumSet.of(TypeSalle.SALLE_DE_GROUPE, TypeSalle.SALLE_DE_REUNION),
            NatureReservation.FORMATION_GROUPE,     EnumSet.of(TypeSalle.SALLE_DE_GROUPE, TypeSalle.SALLE_DE_FORMATION)
    ));

    private final ParametresService parametresService;

    public ReservationValidator(ParametresService parametresService) {
        this.parametresService = parametresService;
    }

    /**
     * Valide que l'heure de fin est postérieure à l'heure de début, que le créneau est compris
     * dans les horaires d'ouverture (US5.1 CA3) et que la durée ne dépasse pas la limite
     * configurée (0 = pas de limite).
     */
    public void validerCreneau(LocalTime heureDebut, LocalTime heureFin) {
        if (heureDebut == null || heureFin == null) {
            throw new IllegalArgumentException("Les heures de début et de fin sont obligatoires.");
        }
        if (!heureFin.isAfter(heureDebut)) {
            throw new IllegalArgumentException("L'heure de fin doit être postérieure à l'heure de début.");
        }

        Parametres parametres = parametresService.getParametres();

        if (heureDebut.isBefore(parametres.getHeureOuverture()) || heureFin.isAfter(parametres.getHeureFermeture())) {
            throw new IllegalArgumentException(
                    "Hors des horaires d'ouverture (" + parametres.getHeureOuverture().format(FORMAT_HEURE)
                            + "–" + parametres.getHeureFermeture().format(FORMAT_HEURE) + ")."
            );
        }

        int dureeMaxMinutes = parametres.getDureeMaxMinutes();
        if (dureeMaxMinutes > 0) {
            long dureeMinutes = Duration.between(heureDebut, heureFin).toMinutes();
            if (dureeMinutes > dureeMaxMinutes) {
                throw new IllegalArgumentException(
                        "La durée maximale d'une réservation est de " + formaterDuree(dureeMaxMinutes) + "."
                );
            }
        }
    }

    /**
     * Valide le nombre de participants d'une réservation (US5.4) :
     * <ul>
     *   <li>CA3 : au moins 1 participant ;</li>
     *   <li>CA2 : pas plus que la capacité de la salle (égalité acceptée), avec la capacité
     *       rappelée dans le message pour que le client sache combien de personnes la salle accepte.</li>
     * </ul>
     * Le contrôle « entier » est fait plus tôt : un nombre décimal (ex. 2.5) est refusé dès la
     * lecture du JSON (voir {@code spring.jackson.deserialization.accept-float-as-int=false}).
     */
    public void validerNombrePersonnes(int nombrePersonnes, Salle salle) {
        if (nombrePersonnes < 1) {
            throw new IllegalArgumentException(MESSAGE_NOMBRE_PERSONNES_INVALIDE);
        }
        if (nombrePersonnes > salle.getCapacite()) {
            throw new IllegalArgumentException(
                    "Le nombre de participants (" + nombrePersonnes + ") dépasse la capacité de la salle "
                            + salle.getNom() + " : " + salle.getCapacite() + " "
                            + (salle.getCapacite() > 1 ? "personnes" : "personne") + " maximum."
            );
        }
    }

    /** Indique si une salle de ce type peut accueillir ce type de réservation (voir la table ci-dessus). */
    public static boolean estCompatible(NatureReservation nature, TypeSalle typeSalle) {
        return SALLES_AUTORISEES.getOrDefault(nature, Set.of()).contains(typeSalle);
    }

    /**
     * Valide que le type de la salle correspond au type de réservation
     * (ex. une formation de groupe est refusée dans un box individuel).
     * Le message rappelle les types de salle acceptés pour que l'utilisateur sache quoi choisir.
     */
    public void validerTypeSalle(NatureReservation nature, Salle salle) {
        if (nature == null) {
            throw new IllegalArgumentException("La nature de la réservation est obligatoire.");
        }
        if (!estCompatible(nature, salle.getType())) {
            // Liste lisible des types acceptés, ex. « Salle de groupe » ou « Salle de formation »
            String typesAcceptes = SALLES_AUTORISEES.get(nature).stream()
                    .map(type -> "« " + type.getLibelle() + " »")
                    .reduce((a, b) -> a + " ou " + b)
                    .orElse("");
            throw new IllegalArgumentException(
                    "Une réservation « " + nature.getLibelle() + " » n'est pas possible dans la salle "
                            + salle.getNom() + " (" + salle.getType().getLibelle() + "). "
                            + "Choisissez une salle de type " + typesAcceptes + "."
            );
        }
    }

    private String formaterDuree(long minutes) {
        if (minutes % 60 == 0) {
            return (minutes / 60) + " h";
        }
        return minutes + " min";
    }
}
