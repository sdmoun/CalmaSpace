package com.calmaspace.gestionsalles.controller;

import com.calmaspace.gestionsalles.dto.ParametresRequest;
import com.calmaspace.gestionsalles.dto.ParametresResponse;
import com.calmaspace.gestionsalles.service.ParametresService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Consultation et modification des paramètres d'exploitation, réservées au gérant (US5.1).
 */
@RestController
@RequestMapping("/api/parametres")
public class ParametresController {

    private final ParametresService parametresService;

    public ParametresController(ParametresService parametresService) {
        this.parametresService = parametresService;
    }

    @GetMapping
    @PreAuthorize("hasRole('GERANT')")
    public ResponseEntity<ParametresResponse> getParametres() {
        return ResponseEntity.ok(parametresService.getParametresResponse());
    }

    @PutMapping
    @PreAuthorize("hasRole('GERANT')")
    public ResponseEntity<ParametresResponse> modifierParametres(@Valid @RequestBody ParametresRequest request) {
        return ResponseEntity.ok(parametresService.modifierParametres(request));
    }
}
