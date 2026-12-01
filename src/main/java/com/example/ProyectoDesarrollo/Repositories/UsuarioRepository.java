package com.example.ProyectoDesarrollo.Repositories;

import com.example.ProyectoDesarrollo.Models.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario,Long>, JpaSpecificationExecutor<Usuario> {
    List<Usuario> findByNombre(String nombre);
    Optional<Usuario> findByDNI(String DNI);
    List<Usuario> findByRol(Usuario.Rol rol);
    List<Usuario> findByEstado(Usuario.Estado estado);

    long countByEstado(Usuario.Estado estado);

    long countByRolAndEstado(Usuario.Rol rol, Usuario.Estado estado);
}
