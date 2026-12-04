package com.calmaspace.gestionsalles.service;

import com.calmaspace.gestionsalles.dto.SalleRequest;
import com.calmaspace.gestionsalles.exception.NomSalleDejaUtiliseException;
import com.calmaspace.gestionsalles.exception.SalleIntrouvableException;
import com.calmaspace.gestionsalles.model.Reservation;
import com.calmaspace.gestionsalles.model.Role;
import com.calmaspace.gestionsalles.model.Salle;
import com.calmaspace.gestionsalles.model.StatutReservation;
import com.calmaspace.gestionsalles.model.TypeSalle;
import com.calmaspace.gestionsalles.model.User;
import com.calmaspace.gestionsalles.repository.ReservationRepository;
import com.calmaspace.gestionsalles.repository.SalleRepository;
import com.calmaspace.gestionsalles.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests d'intégration JPA pour {@link SalleService}.
 */
@DataJpaTest
@Import(SalleService.class)
class SalleServiceTest {

    @Autowired
    private SalleService salleService;

    @Autowired
    private SalleRepository salleRepository;

    @Autowired
    private ReservationRepository reservationRepository;

    @Autowired
    private UserRepository userRepository;

    @Test
    void listerToutes_retourneListeVideQuandAucuneSalleNExiste() {
        List<Salle> salles = salleService.listerToutes();

        assertThat(salles).isEmpty();
    }

    @Test
    void listerToutes_retourneSallesTrieesParNomAvecCaracteristiques() {
        // Insertion dans un ordre non alphabétique avec des statuts actif et désactivé
        Salle salleZenith = new Salle(
                "Salle Zénith",
                TypeSalle.SALLE_DE_FORMATION,
                20,
                Set.of("Vidéoprojecteur", "Tableau blanc")
        );
        salleZenith.setActive(false);

        Salle boxAlpha = new Salle(
                "Box Alpha",
                TypeSalle.BOX_INDIVIDUEL,
                1,
                Set.of("Écran", "Prise USB-C")
        );

        Salle salleMilo = new Salle(
                "Salle Milo",
                TypeSalle.SALLE_DE_REUNION,
                8,
                Set.of("Écran TV", "Visioconférence")
        );

        salleRepository.saveAllAndFlush(List.of(salleZenith, boxAlpha, salleMilo));

        List<Salle> resultat = salleService.listerToutes();

        assertThat(resultat).hasSize(3);
        assertThat(resultat)
                .extracting(Salle::getNom)
                .containsExactly("Box Alpha", "Salle Milo", "Salle Zénith");

        Salle premiere = resultat.get(0);
        assertThat(premiere.getType()).isEqualTo(TypeSalle.BOX_INDIVIDUEL);
        assertThat(premiere.getCapacite()).isEqualTo(1);
        assertThat(premiere.getEquipements()).containsExactlyInAnyOrder("Écran", "Prise USB-C");
        assertThat(premiere.isActive()).isTrue();

        Salle deuxieme = resultat.get(1);
        assertThat(deuxieme.getType()).isEqualTo(TypeSalle.SALLE_DE_REUNION);
        assertThat(deuxieme.getCapacite()).isEqualTo(8);
        assertThat(deuxieme.getEquipements()).containsExactlyInAnyOrder("Écran TV", "Visioconférence");
        assertThat(deuxieme.isActive()).isTrue();

        Salle troisieme = resultat.get(2);
        assertThat(troisieme.getType()).isEqualTo(TypeSalle.SALLE_DE_FORMATION);
        assertThat(troisieme.getCapacite()).isEqualTo(20);
        assertThat(troisieme.getEquipements()).containsExactlyInAnyOrder("Vidéoprojecteur", "Tableau blanc");
        assertThat(troisieme.isActive()).isFalse();
    }

    @Test
    void trouverDetailsActifs_retourneUneSalleActive() {
        Salle salle = salleRepository.saveAndFlush(
                new Salle("Salle Détail", TypeSalle.SALLE_DE_REUNION, 8, Set.of("Écran"))
        );

        Salle resultat = salleService.trouverDetailsActifs(salle.getId());

        assertThat(resultat.getNom()).isEqualTo("Salle Détail");
        assertThat(resultat.getType()).isEqualTo(TypeSalle.SALLE_DE_REUNION);
        assertThat(resultat.getCapacite()).isEqualTo(8);
        assertThat(resultat.getEquipements()).containsExactly("Écran");
    }

    @Test
    void trouverDetailsActifs_salleDesactiveeEstIntrouvable() {
        Salle salle = new Salle("Salle Fermée", TypeSalle.SALLE_DE_GROUPE, 6, Set.of());
        salle.setActive(false);
        salle = salleRepository.saveAndFlush(salle);
        Long id = salle.getId();

        assertThatThrownBy(() -> salleService.trouverDetailsActifs(id))
                .isInstanceOf(SalleIntrouvableException.class)
                .hasMessage("Salle introuvable");
    }

    @Test
    void trouverDetailsActifs_salleInexistanteEstIntrouvable() {
        assertThatThrownBy(() -> salleService.trouverDetailsActifs(999L))
                .isInstanceOf(SalleIntrouvableException.class)
                .hasMessage("Salle introuvable");
    }

    @Test
    void modifier_metAJourChampsAvecNomNettoye() {
        Salle existante = salleRepository.saveAndFlush(
                new Salle("Box Alpha", TypeSalle.BOX_INDIVIDUEL, 1, Set.of("Écran"))
        );

        SalleRequest requete = new SalleRequest(
                "  Salle Horizon  ",
                TypeSalle.SALLE_DE_REUNION,
                10,
                List.of("Vidéoprojecteur", "Tableau blanc", "Vidéoprojecteur", " "),
                false
        );

        Salle modifiee = salleService.modifier(existante.getId(), requete);
        salleRepository.flush();

        assertThat(modifiee.getNom()).isEqualTo("Salle Horizon");
        assertThat(modifiee.getType()).isEqualTo(TypeSalle.SALLE_DE_REUNION);
        assertThat(modifiee.getCapacite()).isEqualTo(10);
        assertThat(modifiee.getEquipements()).containsExactlyInAnyOrder("Vidéoprojecteur", "Tableau blanc");
        // Le statut ne se change plus via modifier() : il passe par changerStatut() (PATCH /{id}/statut),
        // qui vérifie d'abord les réservations futures. La requête envoie active=false, la salle reste active.
        assertThat(modifiee.isActive()).isTrue();
    }

    @Test
    void modifier_refuseNomIdentiqueAUneAutreSalleSansTenirCompteDeLaCasse() {
        salleRepository.saveAndFlush(new Salle("Box Alpha", TypeSalle.BOX_INDIVIDUEL, 1, Set.of()));
        Salle deuxieme = salleRepository.saveAndFlush(
                new Salle("Salle Milo", TypeSalle.SALLE_DE_GROUPE, 4, Set.of())
        );

        SalleRequest requete = new SalleRequest(
                "  box alpha ",
                TypeSalle.SALLE_DE_GROUPE,
                4,
                List.of(),
                true
        );

        assertThatThrownBy(() -> salleService.modifier(deuxieme.getId(), requete))
                .isInstanceOf(NomSalleDejaUtiliseException.class)
                .hasMessage("Une salle porte déjà ce nom");
    }

    @Test
    void modifier_autoriseMemeNomQueLaSalleElleMeme() {
        Salle existante = salleRepository.saveAndFlush(
                new Salle("Box Alpha", TypeSalle.BOX_INDIVIDUEL, 1, Set.of("Écran"))
        );

        SalleRequest requete = new SalleRequest(
                "  box alpha ",
                TypeSalle.BOX_INDIVIDUEL,
                2,
                List.of("Écran", "Casque"),
                true
        );

        Salle modifiee = salleService.modifier(existante.getId(), requete);

        assertThat(modifiee.getNom()).isEqualTo("box alpha");
        assertThat(modifiee.getCapacite()).isEqualTo(2);
        assertThat(modifiee.getEquipements()).containsExactlyInAnyOrder("Écran", "Casque");
    }

    @Test
    void modifier_salleIntrouvable_leveSalleIntrouvableException() {
        SalleRequest requete = new SalleRequest(
                "Salle Inexistante",
                TypeSalle.SALLE_DE_REUNION,
                6,
                List.of(),
                true
        );

        assertThatThrownBy(() -> salleService.modifier(999L, requete))
                .isInstanceOf(SalleIntrouvableException.class)
                .hasMessage("Salle introuvable");
    }

    @Test
    void rechercherDisponibles_combineRechercheEtFiltresTypeEtEquipements() {
        Salle boxAlpha = new Salle("Box Alpha", TypeSalle.BOX_INDIVIDUEL, 1, Set.of("Écran", "Prise USB-C"));
        Salle salleMilo = new Salle("Salle Milo", TypeSalle.SALLE_DE_GROUPE, 6, Set.of("Tableau blanc", "Écran TV"));
        Salle salleHorizon = new Salle("Salle Horizon", TypeSalle.SALLE_DE_REUNION, 10, Set.of("Vidéoprojecteur", "Tableau blanc"));
        Salle salleOrion = new Salle("Salle Orion", TypeSalle.SALLE_DE_REUNION, 12, Set.of("Visioconférence", "Tableau blanc"));
        Salle salleZenith = new Salle("Salle Zénith", TypeSalle.SALLE_DE_FORMATION, 20, Set.of("Vidéoprojecteur", "Tableau blanc"));
        Salle salleArchive = new Salle("Salle Archive", TypeSalle.SALLE_DE_REUNION, 10, Set.of("Vidéoprojecteur"));
        salleArchive.setActive(false);

        salleRepository.saveAllAndFlush(List.of(
                boxAlpha, salleMilo, salleHorizon, salleOrion, salleZenith, salleArchive
        ));

        User client = new User();
        client.setNom("Dupont");
        client.setPrenom("Jean");
        client.setEmail("client-test@calmaspace.com");
        client.setPassword("secret");
        client.setRole(Role.CLIENT);
        client = userRepository.saveAndFlush(client);

        LocalDate date = LocalDate.of(2026, 12, 10);
        // Salle Horizon réservée sur 09:00 - 11:00 (chevauche 10:00 - 12:00)
        reservationRepository.saveAndFlush(new Reservation(
                salleHorizon, client, date, LocalTime.of(9, 0), LocalTime.of(11, 0), 5, StatutReservation.CONFIRMEE
        ));
        // Réservation annulée sur Salle Orion : la salle reste libre
        reservationRepository.saveAndFlush(new Reservation(
                salleOrion, client, date, LocalTime.of(10, 0), LocalTime.of(12, 0), 6, StatutReservation.ANNULEE
        ));

        // CA2 + CA3 : sans filtre, retourne les salles actives >= 6 places libres sur 10:00-12:00
        List<Salle> sansFiltre = salleService.rechercherDisponibles(
                date, LocalTime.of(10, 0), LocalTime.of(12, 0), 6, null, null
        );
        assertThat(sansFiltre)
                .extracting(Salle::getNom)
                .containsExactly("Salle Milo", "Salle Orion", "Salle Zénith");

        // CA1 : filtre par type
        List<Salle> parType = salleService.rechercherDisponibles(
                date, LocalTime.of(10, 0), LocalTime.of(12, 0), 6, TypeSalle.SALLE_DE_REUNION, null
        );
        assertThat(parType)
                .extracting(Salle::getNom)
                .containsExactly("Salle Orion");

        // CA1 : filtre par équipement (insensible à la casse)
        List<Salle> parEquipement = salleService.rechercherDisponibles(
                date, LocalTime.of(10, 0), LocalTime.of(12, 0), 6, null, List.of("vidéoprojecteur")
        );
        assertThat(parEquipement)
                .extracting(Salle::getNom)
                .containsExactly("Salle Zénith");

        // CA4 : combinaison type + équipement sans correspondance
        List<Salle> aucunResultat = salleService.rechercherDisponibles(
                date, LocalTime.of(10, 0), LocalTime.of(12, 0), 6, TypeSalle.SALLE_DE_REUNION, List.of("Vidéoprojecteur")
        );
        assertThat(aucunResultat).isEmpty();
    }

    @Test
    void rechercherDisponibles_heureInvalide_leveIllegalArgumentException() {
        assertThatThrownBy(() -> salleService.rechercherDisponibles(
                LocalDate.of(2026, 12, 10),
                LocalTime.of(14, 0),
                LocalTime.of(12, 0),
                2,
                null,
                null
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("L'heure de début doit être antérieure à l'heure de fin");
    }

    @Test
    void listerEquipementsDisponibles_retourneEquipementsUniquesDesSallesActives() {
        Salle active1 = new Salle("Box Alpha", TypeSalle.BOX_INDIVIDUEL, 1, Set.of("Écran", "Prise USB-C"));
        Salle active2 = new Salle("Salle Milo", TypeSalle.SALLE_DE_GROUPE, 4, Set.of("Écran", "Tableau blanc"));
        Salle inactive = new Salle("Salle Archive", TypeSalle.SALLE_DE_GROUPE, 4, Set.of("Micro"));
        inactive.setActive(false);

        salleRepository.saveAllAndFlush(List.of(active1, active2, inactive));

        List<String> equipements = salleService.listerEquipementsDisponibles();

        assertThat(equipements).containsExactly("Écran", "Prise USB-C", "Tableau blanc");
    }
}
