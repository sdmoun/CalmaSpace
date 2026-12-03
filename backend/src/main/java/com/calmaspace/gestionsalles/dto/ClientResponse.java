package com.calmaspace.gestionsalles.dto;

import com.calmaspace.gestionsalles.model.User;

public record ClientResponse(Long id, String nom, String prenom, String email, String profil, boolean active) {
    public static ClientResponse from(User user) {
        return new ClientResponse(user.getId(), user.getNom(), user.getPrenom(), user.getEmail(),
                user.getProfilType(), user.isActive());
    }
}
