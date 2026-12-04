package com.calmaspace.gestionsalles.config;

import com.calmaspace.gestionsalles.model.NatureReservation;
import com.calmaspace.gestionsalles.model.Reservation;
import com.calmaspace.gestionsalles.model.Role;
import com.calmaspace.gestionsalles.model.Salle;
import com.calmaspace.gestionsalles.model.StatutReservation;
import com.calmaspace.gestionsalles.model.TypeSalle;
import com.calmaspace.gestionsalles.model.User;
import com.calmaspace.gestionsalles.repository.ReservationRepository;
import com.calmaspace.gestionsalles.repository.SalleRepository;
import com.calmaspace.gestionsalles.repository.UserRepository;
import com.calmaspace.gestionsalles.service.ParametresService;
import com.calmaspace.gestionsalles.service.TarifService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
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

    @Override
    public void run(String... args) {
        User client = seedUser("client@calmaspace.com", "Dupont", "Jean", Role.CLIENT);
        seedUser("suivi@calmaspace.com", "Martin", "Lea", Role.AGENT_SUIVI);
        seedUser("paiement@calmaspace.com", "Bernard", "Marc", Role.AGENT_PAIEMENT);
        seedUser("gerant@calmaspace.com", "Sioud", "Amna", Role.GERANT);

        tarifService.initialiserTarifsDeDemonstrationManquants();
        parametresService.initialiserParDefautSiVide();
        seedSallesEtReservations(client);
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
