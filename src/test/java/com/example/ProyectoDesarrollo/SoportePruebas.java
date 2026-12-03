package com.example.ProyectoDesarrollo;

import com.example.ProyectoDesarrollo.Models.Producto;
import com.example.ProyectoDesarrollo.Models.Usuario;
import com.example.ProyectoDesarrollo.Repositories.ProductRepository;
import com.example.ProyectoDesarrollo.Repositories.UsuarioRepository;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/** Utilidades compartidas por las pruebas de integración (perfil test, H2). */
final class SoportePruebas {

    private static final AtomicInteger SECUENCIA = new AtomicInteger(10_000_000);

    private SoportePruebas() {
    }

    /** DNI de 8 dígitos único dentro de la ejecución de pruebas. */
    static String dniUnico() {
        return String.valueOf(SECUENCIA.incrementAndGet());
    }

    static void autenticar(String dni, String rol) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(dni, "n/a",
                        List.of(new SimpleGrantedAuthority("ROLE_" + rol))));
    }

    static void cerrarSesion() {
        SecurityContextHolder.clearContext();
    }

    static Usuario crearUsuario(UsuarioRepository repo, Usuario.Rol rol, Usuario.Estado estado) {
        Usuario u = new Usuario();
        u.setNombre("Prueba");
        u.setApellido("Automatica");
        u.setDNI(dniUnico());
        u.setDireccion("Av. Pruebas 123, Lima");
        u.setPassword("{noop}no-se-usa");
        u.setRol(rol);
        u.setEstado(estado);
        return repo.save(u);
    }

    static Producto crearProducto(ProductRepository repo, String nombre, int stock) {
        Producto p = new Producto();
        p.setNombre(nombre);
        p.setTipo("Pruebas");
        p.setStock(stock);
        p.setPrecio(new BigDecimal("10.00"));
        p.setStockMinimo(1);
        p.setActivo(true);
        return repo.save(p);
    }
}
