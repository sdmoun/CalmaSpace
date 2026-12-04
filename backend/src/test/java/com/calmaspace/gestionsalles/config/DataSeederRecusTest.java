package com.calmaspace.gestionsalles.config;

import com.calmaspace.gestionsalles.model.Reservation;
import com.calmaspace.gestionsalles.model.User;
import com.calmaspace.gestionsalles.repository.RecuPaiementRepository;
import com.calmaspace.gestionsalles.repository.ReservationRepository;
import com.calmaspace.gestionsalles.repository.UserRepository;
import com.calmaspace.gestionsalles.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * US6.6 : les réservations de démonstration payées ont un reçu, donc le client peut l'afficher,
 * l'imprimer et le télécharger, même quand la réservation est passée.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class DataSeederRecusTest {

    @Autowired
    private DataSeeder dataSeeder;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private ReservationRepository reservationRepository;
    @Autowired
    private RecuPaiementRepository recuPaiementRepository;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private MockMvc mockMvc;

    private User clientDemo() {
        return userRepository.findByEmail("client@calmaspace.com").orElseThrow();
    }

    private List<Reservation> reservationsPayees() {
        return reservationRepository.findByClientIdWithSalle(clientDemo().getId()).stream()
                .filter(Reservation::isPayee)
                .toList();
    }

    @Test
    void chaqueReservationPayeeDuClientDeDemo_aUnRecu_memeLaReservationPassee() {
        List<Reservation> payees = reservationsPayees();

        // Le DataSeeder crée une réservation payée passée (il y a 3 jours) et une à venir
        assertThat(payees).anyMatch(reservation -> reservation.getDate().isBefore(LocalDate.now()));
        assertThat(payees).allSatisfy(reservation ->
                assertThat(recuPaiementRepository.findByReservationId(reservation.getId())).isPresent());
    }

    @Test
    void relancerLeSeeder_neCreePasDeRecuEnDouble() {
        long avant = recuPaiementRepository.count();

        dataSeeder.run();

        assertThat(recuPaiementRepository.count()).isEqualTo(avant);
    }

    @Test
    void mesPaiementsDuClientDeDemo_chaquePaiementAUnRecuTelechargeable() throws Exception {
        String jeton = jwtService.generateToken("client@calmaspace.com", Map.of("role", "CLIENT"));

        mockMvc.perform(get("/api/reservations/me/paiements").header("Authorization", "Bearer " + jeton))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lignes[?(@.payee == true)].recuId", everyItem(notNullValue())));

        Long recuPasse = reservationsPayees().stream()
                .filter(reservation -> reservation.getDate().isBefore(LocalDate.now()))
                .map(reservation -> recuPaiementRepository.findByReservationId(reservation.getId()).orElseThrow().getId())
                .findFirst().orElseThrow();
        mockMvc.perform(get("/api/reservations/me/recus/" + recuPasse + "/pdf").header("Authorization", "Bearer " + jeton))
                .andExpect(status().isOk());
    }
}
