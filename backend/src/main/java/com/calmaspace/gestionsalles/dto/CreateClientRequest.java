package com.calmaspace.gestionsalles.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Données nécessaires à l'inscription publique d'un client. */
public record CreateClientRequest(
        @NotBlank(message = "Le nom est obligatoire")
        @Size(max = 100, message = "Le nom ne doit pas dépasser 100 caractères")
        String nom,

        @NotBlank(message = "Le prénom est obligatoire")
        @Size(max = 100, message = "Le prénom ne doit pas dépasser 100 caractères")
        String prenom,

        @NotBlank(message = "L'e-mail est obligatoire")
        @Email(message = "Format d'e-mail invalide")
        @Size(max = 255, message = "L'e-mail ne doit pas dépasser 255 caractères")
        String email,

        @NotBlank(message = "Le mot de passe est obligatoire")
        @Size(min = 6, message = "Le mot de passe doit contenir au moins 6 caractères")
        String password,

        @NotBlank(message = "Le type de profil est obligatoire")
        @Pattern(
                regexp = "ETUDIANT|ELEVE_SECONDAIRE|DEVELOPPEUR|ENTREPRENEUR",
                message = "Choisissez un type de profil valide"
        )
        String profilType,

        @Size(max = 30, message = "Le téléphone ne doit pas dépasser 30 caractères")
        String telephone
) {
}
