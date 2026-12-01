package com.example.ProyectoDesarrollo;

import com.example.ProyectoDesarrollo.Models.DetallePackage;
import com.example.ProyectoDesarrollo.Models.Paquete;
import com.example.ProyectoDesarrollo.Models.Usuario;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class DetallePackageDireccionTests {

    @Test
    void copiaLaDireccionDelUsuarioCuandoElDetalleNoTieneDireccion() {
        Usuario usuario = new Usuario();
        usuario.setDireccion("Av. Prueba 123, Lima");

        Paquete paquete = new Paquete();
        paquete.setUsuario(usuario);

        DetallePackage detalle = new DetallePackage();
        detalle.setPaquete(paquete);

        detalle.antesDeGuardar();

        assertEquals("Av. Prueba 123, Lima", detalle.getDireccionEnvio());
    }

    @Test
    void conservaLaDireccionGuardadaAunqueCambieElUsuario() {
        Usuario usuario = new Usuario();
        usuario.setDireccion("Dirección nueva");

        Paquete paquete = new Paquete();
        paquete.setUsuario(usuario);

        DetallePackage detalle = new DetallePackage();
        detalle.setPaquete(paquete);
        detalle.setDireccionEnvio("Dirección histórica");

        detalle.antesDeGuardar();

        assertEquals("Dirección histórica", detalle.getDireccionEnvio());
    }

    @Test
    void noInventaUnaDireccionSiElUsuarioNoTiene() {
        Paquete paquete = new Paquete();
        paquete.setUsuario(new Usuario());

        DetallePackage detalle = new DetallePackage();
        detalle.setPaquete(paquete);

        detalle.antesDeGuardar();

        assertNull(detalle.getDireccionEnvio());
    }
}
