package com.calmaspace.gestionsalles.config;

import com.calmaspace.gestionsalles.model.ModePaiement;
import com.calmaspace.gestionsalles.model.NatureReservation;
import com.calmaspace.gestionsalles.model.RecuPaiement;
import com.calmaspace.gestionsalles.model.Reservation;
import com.calmaspace.gestionsalles.model.Role;
import com.calmaspace.gestionsalles.model.Salle;
import com.calmaspace.gestionsalles.model.StatutReservation;
import com.calmaspace.gestionsalles.model.TypeSalle;
import com.calmaspace.gestionsalles.model.User;
import com.calmaspace.gestionsalles.repository.RecuPaiementRepository;
import com.calmaspace.gestionsalles.repository.ReservationRepository;
import com.calmaspace.gestionsalles.repository.SalleRepository;
import com.calmaspace.gestionsalles.repository.TarifSalleRepository;
import com.calmaspace.gestionsalles.repository.UserRepository;
import com.calmaspace.gestionsalles.service.CalculateurPrix;
import com.calmaspace.gestionsalles.service.ParametresService;
import com.calmaspace.gestionsalles.service.TarifService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private static final String DEMO_PASSWORD = "Password123!";

    private final UserRepository userRepository;
    private final SalleRepository salleRepository;
    private final ReservationRepository reservationRepository;
    private final PasswordEncoder passwordEncoder;
    private final TarifService tarifService;
    private final ParametresService parametresService;
    private final RecuPaiementRepository recuPaiementRepository;
    private final TarifSalleRepository tarifSalleRepository;
    private final PlatformTransactionManager transactionManager;

    @Override
    public void run(String... args) {
        User client = seedUser("client@calmaspace.com", "Dupont", "Jean", Role.CLIENT);
        seedUser("suivi@calmaspace.com", "Martin", "Lea", Role.AGENT_SUIVI);
        seedUser("paiement@calmaspace.com", "Bernard", "Marc", Role.AGENT_PAIEMENT);
        seedUser("gerant@calmaspace.com", "Sioud", "Amna", Role.GERANT);

        tarifService.initialiserTarifsDeDemonstrationManquants();
        parametresService.initialiserParDefautSiVide();
        seedSallesEtReservations(client);
        seedRecusDesReservationsPayees(client);
    }

    /**
     * US6.6 : les réservations de démonstration marquées « payées » n'avaient pas de reçu,
     * donc le client ne pouvait ni l'afficher, ni l'imprimer, ni le télécharger.
     * On crée le reçu manquant (une seule fois : si le reçu existe déjà, on ne fait rien).
     * Limité au client de démonstration : les vrais paiements passent par l'agent de paiement.
     */
    private void seedRecusDesReservationsPayees(User client) {
        if (client == null) {
            return;
        }
        // Transaction : nécessaire pour lire le client et la salle de chaque réservation
        new TransactionTemplate(transactionManager).executeWithoutResult(status ->
                reservationRepository.findByClientIdWithSalle(client.getId()).stream()
                        .filter(Reservation::isPayee)
                        .filter(reservation -> recuPaiementRepository.findByReservationId(reservation.getId()).isEmpty())
                        .forEach(this::creerRecuDeDemonstration));
    }

    private void creerRecuDeDemonstration(Reservation reservation) {
        tarifSalleRepository.findByTypeSalle(reservation.getSalle().getType()).ifPresent(tarif -> {
            LocalDateTime debut = LocalDateTime.of(reservation.getDate(), reservation.getHeureDebut());
            // Réservation passée : payée à son début ; à venir : payée aujourd'hui (date jamais dans le futur)
            LocalDateTime dateEmission = debut.isBefore(LocalDateTime.now()) ? debut : LocalDateTime.now();
            // Même forme que les vrais numéros (REC-AAAAMMJJ-XXXXXXXX), unique grâce à l'id de la réservation
            String numero = "REC-" + dateEmission.format(DateTimeFormatter.ofPattern("yyyyMMdd"))
                    + "-DEMO" + String.format("%04d", reservation.getId());
            recuPaiementRepository.save(new RecuPaiement(
                    numero,
                    dateEmission,
                    reservation,
                    CalculateurPrix.calculer(reservation.getHeureDebut(), reservation.getHeureFin(), tarif).prix(),
                    ModePaiement.ESPECES
            ));
        });
    }

    private User seedUser(String email, String nom, String prenom, Role role) {
        return userRepository.findByEmail(email).orElseGet(() -> {
            User user = new User();
            user.setEmail(email);
            user.setNom(nom);
            user.setPrenom(prenom);
            user.setPassword(passwordEncoder.encode(DEMO_PASSWORD));
            user.setRole(role);
            user.setProfilType("Standard");
            return userRepository.save(user);
        });
    }

    private void seedSallesEtReservations(User client) {
        if (salleRepository.count() > 0) {
            return;
        }

        Salle boxAlpha = new Salle("Box Alpha", TypeSalle.BOX_INDIVIDUEL, 1, Set.of("Écran", "Prise USB-C"));
        Salle boxZen = new Salle("Box Zen", TypeSalle.BOX_INDIVIDUEL, 2, Set.of("Écran", "Casque audio", "Prise USB-C"));
        Salle salleMilo = new Salle("Salle Milo", TypeSalle.SALLE_DE_GROUPE, 6, Set.of("Tableau blanc", "Écran TV", "Wi-Fi fibre"));
        Salle salleHorizon = new Salle("Salle Horizon", TypeSalle.SALLE_DE_REUNION, 10, Set.of("Vidéoprojecteur", "Visioconférence", "Tableau blanc"));
        Salle salleOrion = new Salle("Salle Orion", TypeSalle.SALLE_DE_REUNION, 12, Set.of("Écran TV", "Visioconférence", "Tableau blanc"));
        Salle salleZenith = new Salle("Salle Zénith", TypeSalle.SALLE_DE_FORMATION, 20, Set.of("Vidéoprojecteur", "Tableau blanc", "Micro", "Wi-Fi fibre"));
        Salle salleArchive = new Salle("Salle Archive", TypeSalle.SALLE_DE_GROUPE, 4, Set.of("Tableau blanc"));
        salleArchive.setActive(false);

        List<Salle> salles = salleRepository.saveAll(List.of(
                boxAlpha, boxZen, salleMilo, salleHorizon, salleOrion, salleZenith, salleArchive
        ));

        if (reservationRepository.count() == 0 && client != null && salles.size() >= 4) {
            // Exemple de réservation aujourd'hui de 14h à 16h sur Salle Horizon pour démontrer la disponibilité
            reservationRepository.saveAll(List.of(
                    new Reservation(
                            salleHorizon,
                            client,
                            LocalDate.now(),
                            LocalTime.of(14, 0),
                            LocalTime.of(16, 0),
                            6,
                            StatutReservation.CONFIRMEE,
                            NatureReservation.REUNION,
                            false
                    ),
                    new Reservation(
                            boxAlpha,
                            client,
                            LocalDate.now().plusDays(2),
                            LocalTime.of(9, 0),
                            LocalTime.of(11, 30),
                            1,
                            StatutReservation.CONFIRMEE,
                            NatureReservation.REVISION_PERSONNELLE,
                            true
                    ),
                    new Reservation(
                            salleMilo,
                            client,
                            LocalDate.now().minusDays(3),
                            LocalTime.of(10, 0),
                            LocalTime.of(12, 0),
                            4,
                            StatutReservation.CONFIRMEE,
                            NatureReservation.FORMATION_GROUPE,
                            true
                    )
            ));
        }
    }
}
