package com.calmaspace.gestionsalles.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class LoginResponse {
    private String token;
    private String role;
    private String nom;
    private String prenom;
    private String email;
}
