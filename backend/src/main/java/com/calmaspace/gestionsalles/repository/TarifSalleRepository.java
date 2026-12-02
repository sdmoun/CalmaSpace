package com.calmaspace.gestionsalles.repository;

import com.calmaspace.gestionsalles.model.TarifSalle;
import com.calmaspace.gestionsalles.model.TypeSalle;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TarifSalleRepository extends JpaRepository<TarifSalle, Long> {

    Optional<TarifSalle> findByTypeSalle(TypeSalle typeSalle);

    List<TarifSalle> findAllByOrderByTypeSalleAsc();
}
