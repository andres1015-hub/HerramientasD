package com.example.ProyectoDesarrollo.Repositories;

import com.example.ProyectoDesarrollo.Models.Idempotencia;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface IdempotenciaRepository extends JpaRepository<Idempotencia, Long> {

    Optional<Idempotencia> findByClave(String clave);

    @Modifying
    @Query("DELETE FROM Idempotencia i WHERE i.creadoEn < :limite")
    int borrarCreadasAntesDe(@Param("limite") LocalDateTime limite);
}
