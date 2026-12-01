package com.example.ProyectoDesarrollo;

import com.example.ProyectoDesarrollo.Exceptions.RecursoNoEncontradoException;
import com.example.ProyectoDesarrollo.Models.Paquete;
import com.example.ProyectoDesarrollo.Models.Usuario;
import com.example.ProyectoDesarrollo.Services.AccesoPaqueteService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AccesoPaqueteServiceTests {

    private final AccesoPaqueteService acceso = new AccesoPaqueteService();

    @AfterEach
    void limpiarContexto() {
        SecurityContextHolder.clearContext();
    }

    private static void autenticar(String dni, String rol) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(dni, "n/a",
                        List.of(new SimpleGrantedAuthority("ROLE_" + rol))));
    }

    private static Paquete paqueteDe(String dni) {
        Usuario usuario = new Usuario();
        usuario.setDNI(dni);
        Paquete paquete = new Paquete();
        paquete.setUsuario(usuario);
        return paquete;
    }

    @Test
    void unUsuarioSoloVeSusPropiosPaquetes() {
        autenticar("11111111", "USER");

        assertEquals("11111111", acceso.dniFiltro());
        assertDoesNotThrow(() -> acceso.verificarLectura(paqueteDe("11111111")));
        assertThrows(RecursoNoEncontradoException.class,
                () -> acceso.verificarLectura(paqueteDe("22222222")));
    }

    @Test
    void administradorYProveedorVenTodosLosPaquetes() {
        autenticar("33333333", "ADMINISTRADOR");
        assertNull(acceso.dniFiltro());
        assertDoesNotThrow(() -> acceso.verificarLectura(paqueteDe("22222222")));

        autenticar("44444444", "PROVEEDOR");
        assertNull(acceso.dniFiltro());
        assertDoesNotThrow(() -> acceso.verificarLectura(paqueteDe("22222222")));
    }
}
