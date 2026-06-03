package com.transportes.guias.repository;

import com.transportes.guias.model.Guia;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface GuiaRepository extends JpaRepository<Guia, Long> {
    List<Guia> findByTransportistaAndFechaCarpeta(String transportista, String fechaCarpeta);
}