package com.calmaspace.gestionsalles.controller;

import com.calmaspace.gestionsalles.model.Role;
import com.calmaspace.gestionsalles.model.User;
import com.calmaspace.gestionsalles.repository.UserRepository;
import com.calmaspace.gestionsalles.security.JwtService;
import com.calmaspace.gestionsalles.security.UserDetailsServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProfileController.class)
class ProfileControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsServiceImpl userDetailsService;

    @MockitoBean
    private PasswordEncoder passwordEncoder;

    private User buildUser(Long id, String nom, String prenom, String email, String telephone,
                            String profilType, Role role) {
        User user = new User();
        user.setId(id);
        user.setNom(nom);
        user.setPrenom(prenom);
        user.setEmail(email);
        user.setTelephone(telephone);
        user.setProfilType(profilType);
        user.setPassword("hash");
        user.setRole(role);
        return user;
    }

    @Test
    @WithMockUser(username = "client@calmaspace.com")
    void getProfile_withAuthenticatedUser_returnsOwnData() throws Exception {
        User user = buildUser(1L, "Dupont", "Jean", "client@calmaspace.com", "0600000000", "Standard", Role.CLIENT);
        when(userRepository.findByEmail("client@calmaspace.com")).thenReturn(Optional.of(user));

        mockMvc.perform(get("/api/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nom").value("Dupont"))
                .andExpect(jsonPath("$.email").value("client@calmaspace.com"))
                .andExpect(jsonPath("$.role").value("CLIENT"));
    }

    @Test
    void getProfile_withoutAuthentication_isRejected() throws Exception {
        mockMvc.perform(get("/api/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "client@calmaspace.com")
    void updateProfile_withValidData_updatesUser() throws Exception {
        User user = buildUser(1L, "Dupont", "Jean", "client@calmaspace.com", "0600000000", "Standard", Role.CLIENT);
        when(userRepository.findByEmail("client@calmaspace.com")).thenReturn(Optional.of(user));

        String body = """
                {"nom":"Dupont","prenom":"Jeanne","email":"client@calmaspace.com","telephone":"0600000000","profilType":"Premium"}
                """;

        mockMvc.perform(put("/api/me").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.prenom").value("Jeanne"))
                .andExpect(jsonPath("$.profilType").value("Premium"));

        verify(userRepository).save(user);
    }

    @Test
    @WithMockUser(username = "client@calmaspace.com")
    void updateProfile_withMalformedEmail_returns400() throws Exception {
        String body = """
                {"nom":"Dupont","prenom":"Jean","email":"pas-un-email","telephone":"0600000000","profilType":"Standard"}
                """;

        mockMvc.perform(put("/api/me").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.email").exists());
    }

    @Test
    @WithMockUser(username = "client@calmaspace.com")
    void updateProfile_withBlankNomAndPrenom_returns400() throws Exception {
        String body = """
                {"nom":"","prenom":"","email":"client@calmaspace.com","telephone":"0600000000","profilType":"Standard"}
                """;

        mockMvc.perform(put("/api/me").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.nom").exists())
                .andExpect(jsonPath("$.fields.prenom").exists());
    }

    @Test
    @WithMockUser(username = "client@calmaspace.com")
    void updateProfile_withRoleFieldInBody_doesNotChangeRole() throws Exception {
        User user = buildUser(1L, "Dupont", "Jean", "client@calmaspace.com", "0600000000", "Standard", Role.CLIENT);
        when(userRepository.findByEmail("client@calmaspace.com")).thenReturn(Optional.of(user));

        String body = """
                {"nom":"Dupont","prenom":"Jean","email":"client@calmaspace.com","telephone":"0600000000","profilType":"Standard","role":"GERANT"}
                """;

        mockMvc.perform(put("/api/me").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("CLIENT"));
    }

    @Test
    @WithMockUser(username = "client@calmaspace.com")
    void updateProfile_withEmailAlreadyUsedByAnotherAccount_returns409() throws Exception {
        User currentUser = buildUser(1L, "Dupont", "Jean", "client@calmaspace.com", "0600000000", "Standard", Role.CLIENT);
        User otherUser = buildUser(2L, "Sioud", "Amna", "gerant@calmaspace.com", null, "Standard", Role.GERANT);
        when(userRepository.findByEmail("client@calmaspace.com")).thenReturn(Optional.of(currentUser));
        when(userRepository.findByEmail("gerant@calmaspace.com")).thenReturn(Optional.of(otherUser));

        String body = """
                {"nom":"Dupont","prenom":"Jean","email":"gerant@calmaspace.com","telephone":"0600000000","profilType":"Standard"}
                """;

        mockMvc.perform(put("/api/me").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    @WithMockUser(username = "client@calmaspace.com")
    void changePassword_withCorrectCurrentPassword_updatesPassword() throws Exception {
        User user = buildUser(1L, "Dupont", "Jean", "client@calmaspace.com", "0600000000", "Standard", Role.CLIENT);
        user.setPassword("hashed-old-password");
        when(userRepository.findByEmail("client@calmaspace.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("ancienMdp123", "hashed-old-password")).thenReturn(true);
        when(passwordEncoder.encode("nouveauMdp123")).thenReturn("hashed-new-password");

        String body = """
                {"currentPassword":"ancienMdp123","newPassword":"nouveauMdp123"}
                """;

        mockMvc.perform(put("/api/me/password").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").exists());

        verify(userRepository).save(user);
    }

    @Test
    @WithMockUser(username = "client@calmaspace.com")
    void changePassword_withWrongCurrentPassword_returns400() throws Exception {
        User user = buildUser(1L, "Dupont", "Jean", "client@calmaspace.com", "0600000000", "Standard", Role.CLIENT);
        user.setPassword("hashed-old-password");
        when(userRepository.findByEmail("client@calmaspace.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("mauvaisMdp", "hashed-old-password")).thenReturn(false);

        String body = """
                {"currentPassword":"mauvaisMdp","newPassword":"nouveauMdp123"}
                """;

        mockMvc.perform(put("/api/me/password").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    @WithMockUser(username = "client@calmaspace.com")
    void changePassword_withTooShortNewPassword_returns400() throws Exception {
        String body = """
                {"currentPassword":"ancienMdp123","newPassword":"court"}
                """;

        mockMvc.perform(put("/api/me/password").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.newPassword").exists());
    }
}
