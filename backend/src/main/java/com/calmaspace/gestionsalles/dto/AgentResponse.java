package com.calmaspace.gestionsalles.dto;

import com.calmaspace.gestionsalles.model.Role;
import com.calmaspace.gestionsalles.model.User;

/**
 * DTO exposant les informations d'un compte agent sans mot de passe.
 */
public record AgentResponse(
        Long id,
        String nom,
        String prenom,
        String email,
        String role,
        String roleLabel
) {

    public static AgentResponse from(User user) {
        return new AgentResponse(
                user.getId(),
                user.getNom(),
                user.getPrenom(),
                user.getEmail(),
                user.getRole().name(),
                formatRole(user.getRole())
        );
    }

    private static String formatRole(Role role) {
        if (role == null) {
            return "";
        }
        return switch (role) {
            case AGENT_SUIVI -> "Agent de suivi";
            case AGENT_PAIEMENT -> "Agent de paiement";
            case CLIENT -> "Client";
            case GERANT -> "Gérant";
        };
    }
}
