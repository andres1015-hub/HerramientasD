package com.example.ProyectoDesarrollo.Services;

import com.example.ProyectoDesarrollo.Exceptions.RecursoNoEncontradoException;
import com.example.ProyectoDesarrollo.Models.Paquete;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

/**
 * Define quién puede ver un paquete: su creador, el administrador y el proveedor.
 * Un usuario ajeno no debe saber que el paquete existe, por eso se responde
 * "no encontrado" en lugar de "acceso denegado".
 */
@Service
public class AccesoPaqueteService {

    public boolean verTodos() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return false;
        }
        return auth.getAuthorities().stream()
                .map(a -> a.getAuthority())
                .anyMatch(rol -> "ROLE_ADMINISTRADOR".equals(rol) || "ROLE_PROVEEDOR".equals(rol));
    }

    public String dniActual() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            throw new AuthenticationCredentialsNotFoundException("Debes iniciar sesión para ver paquetes");
        }
        return auth.getName();
    }

    /** null significa sin restricción; si no, solo se listan los paquetes de ese DNI. */
    public String dniFiltro() {
        return verTodos() ? null : dniActual();
    }

    /** ¿El usuario con sesión es quien creó el pedido? */
    public boolean esCreador(Paquete paquete) {
        return paquete != null && paquete.getUsuario() != null
                && dniActual().equals(paquete.getUsuario().getDNI());
    }

    public void verificarLectura(Paquete paquete) {
        if (paquete == null || verTodos()) {
            return;
        }
        String dni = dniActual();
        if (paquete.getUsuario() == null || !dni.equals(paquete.getUsuario().getDNI())) {
            throw new RecursoNoEncontradoException("Paquete no encontrado");
        }
    }
}
