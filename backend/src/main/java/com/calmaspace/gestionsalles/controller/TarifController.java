package com.calmaspace.gestionsalles.controller;

import com.calmaspace.gestionsalles.dto.TarifResponse;
import com.calmaspace.gestionsalles.dto.TarifUpdateRequest;
import com.calmaspace.gestionsalles.model.TypeSalle;
import com.calmaspace.gestionsalles.service.TarifService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Pricing is reserved for the GERANT role (GDS-51 CA1/CA4).
 */
@RestController
@RequestMapping("/api/tarifs")
public class TarifController {

    private final TarifService tarifService;

    public TarifController(TarifService tarifService) {
        this.tarifService = tarifService;
    }

    @GetMapping
    @PreAuthorize("hasRole('GERANT')")
    public ResponseEntity<List<TarifResponse>> listTarifs() {
        return ResponseEntity.ok(tarifService.listerTarifs());
    }

    @PutMapping("/{typeSalle}")
    @PreAuthorize("hasRole('GERANT')")
    public ResponseEntity<TarifResponse> modifierTarif(
            @PathVariable TypeSalle typeSalle,
            @Valid @RequestBody TarifUpdateRequest request
    ) {
        return ResponseEntity.ok(tarifService.modifierTarif(typeSalle, request));
    }
}
