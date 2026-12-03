package com.calmaspace.gestionsalles.dto;

import com.calmaspace.gestionsalles.model.User;

public record ClientRegistrationResponse(
        Long id,
        String nom,
        String prenom,
        String email,
        String telephone,
        String profilType,
        String role
) {

    public static ClientRegistrationResponse from(User user) {
        return new ClientRegistrationResponse(
                user.getId(),
                user.getNom(),
                user.getPrenom(),
                user.getEmail(),
                user.getTelephone(),
                user.getProfilType(),
                user.getRole().name()
        );
    }
}
