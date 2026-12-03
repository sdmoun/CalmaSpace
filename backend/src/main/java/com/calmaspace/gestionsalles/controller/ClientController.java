package com.calmaspace.gestionsalles.controller;

import com.calmaspace.gestionsalles.dto.ClientResponse;
import com.calmaspace.gestionsalles.dto.ReservationHistoriqueResponse;
import com.calmaspace.gestionsalles.model.Role;
import com.calmaspace.gestionsalles.repository.ReservationRepository;
import com.calmaspace.gestionsalles.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/clients")
@RequiredArgsConstructor
@PreAuthorize("hasRole('GERANT')")
public class ClientController {

    private final UserRepository userRepository;
    private final ReservationRepository reservationRepository;

    @GetMapping
    public List<ClientResponse> listerClients() {
        return userRepository.findByRoleOrderByNomAscPrenomAsc(Role.CLIENT).stream()
                .map(ClientResponse::from).toList();
    }

    @PatchMapping("/{id}/desactivation")
    public ResponseEntity<?> desactiverClient(@PathVariable Long id) {
        return userRepository.findById(id)
                .filter(user -> user.getRole() == Role.CLIENT)
                .map(user -> {
                    user.setActive(false);
                    userRepository.save(user);
                    return ResponseEntity.ok(ClientResponse.from(user));
                })
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PatchMapping("/{id}/activation")
    public ResponseEntity<?> reactiverClient(@PathVariable Long id) {
        return userRepository.findById(id)
                .filter(user -> user.getRole() == Role.CLIENT)
                .map(user -> {
                    user.setActive(true);
                    userRepository.save(user);
                    return ResponseEntity.ok(ClientResponse.from(user));
                })
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/{id}/reservations")
    public ResponseEntity<?> historiqueReservations(@PathVariable Long id) {
        if (userRepository.findById(id).filter(user -> user.getRole() == Role.CLIENT).isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        List<ReservationHistoriqueResponse> reservations = reservationRepository
                .findByClientIdOrderByDateDescHeureDebutDesc(id).stream()
                .map(ReservationHistoriqueResponse::from).toList();
        return ResponseEntity.ok(Map.of("reservations", reservations));
    }
}
