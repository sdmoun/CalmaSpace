package com.calmaspace.gestionsalles.controller;

import com.calmaspace.gestionsalles.dto.AgentResponse;
import com.calmaspace.gestionsalles.dto.CreateAgentRequest;
import com.calmaspace.gestionsalles.model.User;
import com.calmaspace.gestionsalles.service.AgentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Contrôleur REST de création et de consultation des comptes agents, réservé au gérant.
 */
@RestController
@RequestMapping("/api/agents")
public class AgentController {

    private final AgentService agentService;

    public AgentController(AgentService agentService) {
        this.agentService = agentService;
    }

    /**
     * Retourne la liste des agents de suivi et de paiement.
     */
    @GetMapping
    @PreAuthorize("hasRole('GERANT')")
    public ResponseEntity<List<AgentResponse>> listAgents() {
        List<AgentResponse> agents = agentService.listerAgents().stream()
                .map(AgentResponse::from)
                .toList();
        return ResponseEntity.ok(agents);
    }

    /**
     * Crée un compte d'agent de suivi ou d'agent de paiement.
     */
    @PostMapping
    @PreAuthorize("hasRole('GERANT')")
    public ResponseEntity<AgentResponse> createAgent(@Valid @RequestBody CreateAgentRequest request) {
        User agent = agentService.creerAgent(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(AgentResponse.from(agent));
    }
}
