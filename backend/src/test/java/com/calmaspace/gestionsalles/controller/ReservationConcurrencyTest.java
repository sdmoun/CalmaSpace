package com.calmaspace.gestionsalles.controller;

import com.calmaspace.gestionsalles.model.Role;
import com.calmaspace.gestionsalles.model.Salle;
import com.calmaspace.gestionsalles.model.TypeSalle;
import com.calmaspace.gestionsalles.model.User;
import com.calmaspace.gestionsalles.repository.ReservationRepository;
import com.calmaspace.gestionsalles.repository.SalleRepository;
import com.calmaspace.gestionsalles.repository.UserRepository;
import com.calmaspace.gestionsalles.security.JwtService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Test de concurrence US5.3 CA3 : deux demandes simultanées sur le même créneau de la même
 * salle ne doivent produire qu'une seule réservation confirmée.
 *
 * <p>Volontairement SANS {@code @Transactional} : si le test partageait une seule transaction
 * entre les deux threads, le verrou pessimiste ne serait jamais réellement contesté et le test
 * ne prouverait rien. Les données créées sont donc committées pour de vrai, puis nettoyées
 * manuellement après chaque test.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ReservationConcurrencyTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SalleRepository salleRepository;

    @Autowired
    private ReservationRepository reservationRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private User clientA;
    private User clientB;
    private Salle salle;

    @BeforeEach
    void setUp() {
        clientA = creerUtilisateur("concurrenceA@test.com");
        clientB = creerUtilisateur("concurrenceB@test.com");
        salle = salleRepository.save(
                new Salle("Salle Concurrence US5.3", TypeSalle.SALLE_DE_REUNION, 10, Set.of()));
    }

    @AfterEach
    void nettoyer() {
        reservationRepository.findAll().stream()
                .filter(r -> r.getSalle().getId().equals(salle.getId()))
                .forEach(r -> reservationRepository.deleteById(r.getId()));
        salleRepository.deleteById(salle.getId());
        userRepository.deleteById(clientA.getId());
        userRepository.deleteById(clientB.getId());
    }

    private User creerUtilisateur(String email) {
        User user = new User();
        user.setEmail(email);
        user.setNom("Test");
        user.setPrenom("Concurrence");
        user.setTelephone("0600000000");
        user.setProfilType("Standard");
        user.setPassword(passwordEncoder.encode("Password123!"));
        user.setRole(Role.CLIENT);
        return userRepository.save(user);
    }

    private String tokenPour(User user) {
        return jwtService.generateToken(user.getEmail(), Map.of("role", user.getRole().name()));
    }

    @Test
    void creerReservation_deuxDemandesSimultaneesSurLeMemeCreneau_uneSeuleReussit() throws Exception {
        LocalDate dateFuture = LocalDate.now().plusDays(60);
        String body = """
                {"salleId":%d,"date":"%s","heureDebut":"09:00","heureFin":"10:00","nombrePersonnes":2,"nature":"REUNION"}
                """.formatted(salle.getId(), dateFuture);

        CountDownLatch depart = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        Callable<Integer> requeteA = creerRequete(depart, tokenPour(clientA), body);
        Callable<Integer> requeteB = creerRequete(depart, tokenPour(clientB), body);

        Future<Integer> futureA = executor.submit(requeteA);
        Future<Integer> futureB = executor.submit(requeteB);
        depart.countDown(); // libère les deux threads au même instant

        int statutA = futureA.get(10, TimeUnit.SECONDS);
        int statutB = futureB.get(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(List.of(statutA, statutB)).containsExactlyInAnyOrder(201, 409);

        long reservationsEnregistrees = reservationRepository.findAll().stream()
                .filter(r -> r.getSalle().getId().equals(salle.getId()))
                .count();
        assertThat(reservationsEnregistrees).isEqualTo(1);
    }

    private Callable<Integer> creerRequete(CountDownLatch depart, String token, String body) {
        return () -> {
            depart.await();
            return mockMvc.perform(post("/api/reservations")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andReturn().getResponse().getStatus();
        };
    }
}
