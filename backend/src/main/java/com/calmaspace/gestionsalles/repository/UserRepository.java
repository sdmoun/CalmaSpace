package com.calmaspace.gestionsalles.repository;

import com.calmaspace.gestionsalles.model.Role;
import com.calmaspace.gestionsalles.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    List<User> findByRoleInOrderByNomAscPrenomAsc(List<Role> roles);

    List<User> findByRoleOrderByNomAscPrenomAsc(Role role);
}
