package com.calmaspace.gestionsalles.controller;

import com.calmaspace.gestionsalles.model.ModePaiement;
import com.calmaspace.gestionsalles.model.NatureReservation;
import com.calmaspace.gestionsalles.model.RecuPaiement;
import com.calmaspace.gestionsalles.model.Reservation;
import com.calmaspace.gestionsalles.model.Role;
import com.calmaspace.gestionsalles.model.Salle;
import com.calmaspace.gestionsalles.model.StatutReservation;
import com.calmaspace.gestionsalles.model.TarifSalle;
import com.calmaspace.gestionsalles.model.TypeSalle;
import com.calmaspace.gestionsalles.model.User;
import com.calmaspace.gestionsalles.repository.RecuPaiementRepository;
import com.calmaspace.gestionsalles.repository.ReservationRepository;
import com.calmaspace.gestionsalles.repository.SalleRepository;
import com.calmaspace.gestionsalles.repository.TarifSalleRepository;
import com.calmaspace.gestionsalles.repository.UserRepository;
import com.calmaspace.gestionsalles.security.JwtService;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * US6.6 (GDS-202) : historique des paiements du client et téléchargement de ses reçus.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class MesPaiementsControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private SalleRepository salleRepository;
    @Autowired
    private ReservationRepository reservationRepository;
    @Autowired
    private RecuPaiementRepository recuPaiementRepository;
    @Autowired
    private TarifSalleRepository tarifSalleRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private JwtService jwtService;

    private User alice;
    private User bob;
    private User agentPaiement;
    private Salle salle;
    private RecuPaiement recuRecentAlice;
    private RecuPaiement recuAncienAlice;
    private RecuPaiement recuBob;
    private Reservation nonPayeeAlice;

    @BeforeEach
    void setUp() {
        alice = creerUtilisateur("alice.paie@test.com", "Martin", "Alice", Role.CLIENT);
        bob = creerUtilisateur("bob.paie@test.com", "Durand", "Bob", Role.CLIENT);
        agentPaiement = creerUtilisateur("paiement.paie@test.com", "Caisse", "Nora", Role.AGENT_PAIEMENT);
        salle = salleRepository.save(new Salle("Salle Paiements", TypeSalle.SALLE_DE_REUNION, 8, Set.of()));
        fixerTarif(TypeSalle.SALLE_DE_REUNION, "30.000", "180.000");

        LocalDate jour = LocalDate.now().plusDays(60);
        // Alice : 2 paiements (un ancien, un récent), 1 réservation non payée, 1 annulée non payée
        recuAncienAlice = payer(reserver(alice, jour, 9, 10), "REC-20261101-AAAA0001",
                LocalDateTime.of(2026, 11, 1, 10, 0), "30.000", ModePaiement.ESPECES);
        recuRecentAlice = payer(reserver(alice, jour, 11, 13), "REC-20261120-AAAA0002",
                LocalDateTime.of(2026, 11, 20, 15, 30), "60.000", ModePaiement.CARTE);
        nonPayeeAlice = reservationRepository.save(new Reservation(salle, alice, jour.plusDays(1),
                LocalTime.of(14, 0), LocalTime.of(15, 30), 2, StatutReservation.CONFIRMEE, NatureReservation.REUNION, false));
        reservationRepository.save(new Reservation(salle, alice, jour.plusDays(2),
                LocalTime.of(14, 0), LocalTime.of(15, 0), 2, StatutReservation.ANNULEE, NatureReservation.REUNION, false));
        // Bob : 1 paiement
        recuBob = payer(reserver(bob, jour, 16, 17), "REC-20261121-BBBB0001",
                LocalDateTime.of(2026, 11, 21, 9, 0), "30.000", ModePaiement.ESPECES);
    }

    // ---------- Données de test ----------

    private User creerUtilisateur(String email, String nom, String prenom, Role role) {
        User user = new User();
        user.setEmail(email);
        user.setNom(nom);
        user.setPrenom(prenom);
        user.setTelephone("0600000000");
        user.setProfilType("Standard");
        user.setPassword(passwordEncoder.encode("Password123!"));
        user.setRole(role);
        return userRepository.save(user);
    }

    private void fixerTarif(TypeSalle type, String horaire, String journalier) {
        TarifSalle tarif = tarifSalleRepository.findByTypeSalle(type)
                .orElseGet(() -> new TarifSalle(type, BigDecimal.ONE, BigDecimal.ONE));
        tarif.setTarifHoraire(new BigDecimal(horaire));
        tarif.setTarifJournalier(new BigDecimal(journalier));
        tarifSalleRepository.save(tarif);
    }

    private Reservation reserver(User client, LocalDate date, int debut, int fin) {
        return reservationRepository.save(new Reservation(salle, client, date, LocalTime.of(debut, 0),
                LocalTime.of(fin, 0), 2, StatutReservation.CONFIRMEE, NatureReservation.REUNION, false));
    }

    /** Simule ce que fait l'agent de paiement : réservation payée + reçu. */
    private RecuPaiement payer(Reservation reservation, String numero, LocalDateTime le, String montant, ModePaiement mode) {
        reservation.setPayee(true);
        reservationRepository.save(reservation);
        return recuPaiementRepository.save(new RecuPaiement(numero, le, reservation, new BigDecimal(montant), mode));
    }

    private String bearer(User user) {
        return "Bearer " + jwtService.generateToken(user.getEmail(), Map.of("role", user.getRole().name()));
    }

    // ---------- CA1, CA2, CA6 : historique ----------

    @Test
    void mesPaiements_nonPayeesDAbordPuisPaiementsDuPlusRecentAuPlusAncien() throws Exception {
        mockMvc.perform(get("/api/reservations/me/paiements").header("Authorization", bearer(alice)))
                .andExpect(status().isOk())
                // CA2 : 30 + 60 = 90 (la réservation non payée ne compte pas)
                .andExpect(jsonPath("$.totalPaye").value(90.0))
                // L'annulée n'apparaît pas, ni le paiement de Bob
                .andExpect(jsonPath("$.lignes", hasSize(3)))
                // CA6 : non payée, sans reçu ; montant = prix à payer (1 h 30 × 30 DT/h)
                .andExpect(jsonPath("$.lignes[0].reservationId").value(nonPayeeAlice.getId()))
                .andExpect(jsonPath("$.lignes[0].payee").value(false))
                .andExpect(jsonPath("$.lignes[0].montant").value(45.0))
                .andExpect(jsonPath("$.lignes[0].recuId").doesNotExist())
                .andExpect(jsonPath("$.lignes[0].numeroRecu").doesNotExist())
                // CA1 : paiements du plus récent au plus ancien, avec toutes les informations
                .andExpect(jsonPath("$.lignes[1].numeroRecu").value("REC-20261120-AAAA0002"))
                .andExpect(jsonPath("$.lignes[1].payee").value(true))
                .andExpect(jsonPath("$.lignes[1].recuId").value(recuRecentAlice.getId()))
                .andExpect(jsonPath("$.lignes[1].salleNom").value("Salle Paiements"))
                .andExpect(jsonPath("$.lignes[1].heureDebut").value("11:00:00"))
                .andExpect(jsonPath("$.lignes[1].heureFin").value("13:00:00"))
                .andExpect(jsonPath("$.lignes[1].montant").value(60.0))
                .andExpect(jsonPath("$.lignes[1].modePaiement").value("Carte bancaire"))
                .andExpect(jsonPath("$.lignes[1].datePaiement").value("2026-11-20T15:30:00"))
                .andExpect(jsonPath("$.lignes[2].numeroRecu").value("REC-20261101-AAAA0001"));
    }

    @Test
    void mesPaiements_clientSansReservation_listeVideEtTotalZero() throws Exception {
        User nouveau = creerUtilisateur("nouveau.paie@test.com", "Neuf", "Nina", Role.CLIENT);

        mockMvc.perform(get("/api/reservations/me/paiements").header("Authorization", bearer(nouveau)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPaye").value(0))
                .andExpect(jsonPath("$.lignes", hasSize(0)));
    }

    @Test
    void mesPaiements_reserveAuxClients() throws Exception {
        // CA5
        mockMvc.perform(get("/api/reservations/me/paiements").header("Authorization", bearer(agentPaiement)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/reservations/me/paiements"))
                .andExpect(status().isUnauthorized());
    }

    // ---------- CA3 : afficher son reçu ----------

    @Test
    void monRecu_renvoieLeRecuComplet() throws Exception {
        mockMvc.perform(get("/api/reservations/me/recus/" + recuRecentAlice.getId()).header("Authorization", bearer(alice)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.numero").value("REC-20261120-AAAA0002"))
                .andExpect(jsonPath("$.clientNom").value("Alice Martin"))
                .andExpect(jsonPath("$.clientEmail").value("alice.paie@test.com"))
                .andExpect(jsonPath("$.salleNom").value("Salle Paiements"))
                .andExpect(jsonPath("$.montant").value(60.0))
                .andExpect(jsonPath("$.modePaiement").value("Carte bancaire"));
    }

    // ---------- CA5 : jamais le reçu d'un autre client ----------

    @Test
    void recuDUnAutreClient_refuseEn403_enJsonCommeEnPdf() throws Exception {
        mockMvc.perform(get("/api/reservations/me/recus/" + recuBob.getId()).header("Authorization", bearer(alice)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/reservations/me/recus/" + recuBob.getId() + "/pdf").header("Authorization", bearer(alice)))
                .andExpect(status().isForbidden());
    }

    @Test
    void recuInexistant_404() throws Exception {
        mockMvc.perform(get("/api/reservations/me/recus/999999").header("Authorization", bearer(alice)))
                .andExpect(status().isNotFound());
    }

    // ---------- CA4 : télécharger le reçu en PDF ----------

    @Test
    void recuPdf_estUnFichierPdfNommeAvecLeNumeroEtContenantLeRecu() throws Exception {
        MvcResult resultat = mockMvc.perform(get("/api/reservations/me/recus/" + recuRecentAlice.getId() + "/pdf")
                        .header("Authorization", bearer(alice)))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        containsString("attachment; filename=\"recu-REC-20261120-AAAA0002.pdf\"")))
                .andReturn();

        byte[] pdf = resultat.getResponse().getContentAsByteArray();
        // Un fichier PDF commence toujours par « %PDF »
        assertThat(new String(pdf, 0, 4)).isEqualTo("%PDF");

        // Les mêmes informations que le reçu de l'agent de paiement
        PdfReader lecteur = new PdfReader(pdf);
        String texte = new PdfTextExtractor(lecteur).getTextFromPage(1);
        lecteur.close();
        assertThat(texte)
                .contains("Reçu de paiement")
                .contains("REC-20261120-AAAA0002")
                .contains("20 novembre 2026 à 15:30")
                .contains("Alice Martin")
                .contains("alice.paie@test.com")
                .contains("Salle Paiements")
                .contains("11:00 – 13:00")
                .contains("60.000 TND")
                .contains("Carte bancaire");
    }

    // ---------- Réservation payée SANS reçu (ex. données de démonstration) ----------

    @Test
    void reservationPayeeEtPasseeSansRecu_apparaitQuandMemeSansBoutonDeRecu() throws Exception {
        // Comme le DataSeeder : payee = true mais aucun reçu enregistré
        Reservation payeeSansRecu = reservationRepository.save(new Reservation(salle, alice,
                LocalDate.now().minusDays(3), LocalTime.of(10, 0), LocalTime.of(12, 0), 2,
                StatutReservation.CONFIRMEE, NatureReservation.REUNION, true));

        mockMvc.perform(get("/api/reservations/me/paiements").header("Authorization", bearer(alice)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lignes", hasSize(4)))
                // Après les paiements avec reçu
                .andExpect(jsonPath("$.lignes[3].reservationId").value(payeeSansRecu.getId()))
                .andExpect(jsonPath("$.lignes[3].payee").value(true))
                .andExpect(jsonPath("$.lignes[3].recuId").doesNotExist())
                // Prix de la réservation : 2 h × 30 DT/h
                .andExpect(jsonPath("$.lignes[3].montant").value(60.0))
                // Compté dans le total payé : 30 + 60 (reçus) + 60
                .andExpect(jsonPath("$.totalPaye").value(150.0));
    }
}
