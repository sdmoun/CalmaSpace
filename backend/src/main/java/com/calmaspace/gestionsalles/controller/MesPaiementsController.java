package com.calmaspace.gestionsalles.controller;

import com.calmaspace.gestionsalles.dto.MesPaiementsResponse;
import com.calmaspace.gestionsalles.dto.RecuPaiementResponse;
import com.calmaspace.gestionsalles.service.MesPaiementsService;
import com.calmaspace.gestionsalles.service.RecuPdfGenerateur;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * US6.6 : historique des paiements et reçus du client connecté.
 * Toujours limité au client du jeton : il n'y a pas d'identifiant de client dans l'URL.
 */
@RestController
@RequestMapping("/api/reservations/me")
@RequiredArgsConstructor
public class MesPaiementsController {

    private final MesPaiementsService mesPaiementsService;

    @GetMapping("/paiements")
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<MesPaiementsResponse> mesPaiements(Authentication authentication) {
        return ResponseEntity.ok(mesPaiementsService.mesPaiements(authentication.getName()));
    }

    @GetMapping("/recus/{id}")
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<RecuPaiementResponse> monRecu(@PathVariable Long id, Authentication authentication) {
        return ResponseEntity.ok(mesPaiementsService.recuDuClient(authentication.getName(), id));
    }

    /** Téléchargement du reçu en PDF : le navigateur l'enregistre sous « recu-REC-....pdf ». */
    @GetMapping(value = "/recus/{id}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<byte[]> monRecuPdf(@PathVariable Long id, Authentication authentication) {
        // CA5 : même contrôle que pour l'affichage (reçu d'un autre client -> 403)
        RecuPaiementResponse recu = mesPaiementsService.recuDuClient(authentication.getName(), id);
        byte[] pdf = RecuPdfGenerateur.generer(recu);
        ContentDisposition piece = ContentDisposition.attachment()
                .filename("recu-" + recu.numero() + ".pdf")
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, piece.toString())
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
}
