package com.example.ProyectoDesarrollo.Config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UrlPublicaTests {

    @Test
    void conUrlPublicaElEnlaceDelQrEsAbsoluto() {
        UrlPublica url = new UrlPublica("https://Herramientas.Ejemplo.com/");
        assertTrue(url.configurada());
        assertEquals("https://herramientas.ejemplo.com/operaciones/paquetes?detalle=42&recepcion=1", url.enlaceRecepcion(42));
    }

    @Test
    void conservaPuertoYRutaBase() {
        assertEquals("https://ejemplo.com:8443/app/operaciones/paquetes?detalle=7&recepcion=1",
                new UrlPublica("https://ejemplo.com:8443/app//").enlaceRecepcion(7));
    }

    @Test
    void sinUrlPublicaElEnlaceEsRelativo() {
        UrlPublica url = new UrlPublica("  ");
        assertFalse(url.configurada());
        assertEquals("/operaciones/paquetes?detalle=5&recepcion=1", url.enlaceRecepcion(5));
    }

    @Test
    void rechazaValoresQueNoSonUnaDireccionWeb() {
        assertThrows(IllegalStateException.class, () -> new UrlPublica("ftp://ejemplo.com"));
        assertThrows(IllegalStateException.class, () -> new UrlPublica("ejemplo.com"));
        assertThrows(IllegalStateException.class, () -> new UrlPublica("https://ejemplo.com/?x=1"));
        assertThrows(IllegalStateException.class, () -> new UrlPublica("https://usuario@ejemplo.com"));
    }
}
