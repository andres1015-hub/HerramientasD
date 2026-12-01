package com.example.ProyectoDesarrollo.Repositories;

import com.example.ProyectoDesarrollo.Models.Paquete;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PaqueteRepository extends JpaRepository<Paquete, Long>, JpaSpecificationExecutor<Paquete> {

    @EntityGraph(attributePaths = {"usuario", "detalles", "detalles.producto"})
    List<Paquete> findAllByOrderByIdPaqueteDesc();

    /** Últimos paquetes creados por un usuario concreto (visibilidad de USER). */
    @EntityGraph(attributePaths = {"usuario", "detalles", "detalles.producto"})
    @Query("SELECT p FROM Paquete p WHERE p.usuario.DNI = :dni ORDER BY p.idPaquete DESC")
    List<Paquete> findRecientesPorUsuario(@Param("dni") String dni, Pageable pageable);

    @EntityGraph(attributePaths = {"usuario", "detalles", "detalles.producto"})
    @Query("SELECT p FROM Paquete p WHERE p.idPaquete = :id")
    Optional<Paquete> findByIdWithRelations(@Param("id") Long id);

    /** Igual que {@link #findByIdWithRelations(Long)} pero con bloqueo para cambios de estado. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Paquete p WHERE p.idPaquete = :id")
    Optional<Paquete> findByIdWithRelationsForUpdate(@Param("id") Long id);

    @Query("SELECT COUNT(p) FROM Paquete p WHERE LOWER(p.nPedido) = LOWER(:pedido)")
    long contarPorPedido(@Param("pedido") String pedido);

    /** Listado filtrado y paginado; carga el usuario junto con el paquete. */
    @Override
    @EntityGraph(attributePaths = {"usuario"})
    Page<Paquete> findAll(Specification<Paquete> spec, Pageable pageable);

    @Query("SELECT p.estado, COUNT(p) FROM Paquete p GROUP BY p.estado")
    List<Object[]> contarPorEstado();
}
