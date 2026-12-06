package com.example.ProyectoDesarrollo.Security;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IntentosLoginTests {

    /** Reloj manipulable para simular el paso del tiempo. */
    private static final class RelojPrueba extends Clock {
        private Instant ahora = Instant.parse("2026-12-05T15:00:00Z");
        void avanzar(Duration d) { ahora = ahora.plus(d); }
        @Override public ZoneId getZone() { return ZoneId.of("UTC"); }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return ahora; }
    }

    @Test
    void cincoFallosBloqueanElDniDuranteQuinceMinutos() {
        RelojPrueba reloj = new RelojPrueba();
        IntentosLogin intentos = new IntentosLogin(reloj);

        for (int i = 0; i < IntentosLogin.MAX_FALLOS_DNI - 1; i++) {
            intentos.registrarFallo("12345678", "10.0.0." + i);
        }
        assertFalse(intentos.bloqueado("12345678", "10.0.0.99"));

        intentos.registrarFallo("12345678", "10.0.0.50");
        assertTrue(intentos.bloqueado("12345678", "10.0.0.99"), "Bloqueo por DNI aunque cambie la IP");
        assertFalse(intentos.bloqueado("87654321", "10.0.0.99"), "Otros DNI no se ven afectados");

        reloj.avanzar(IntentosLogin.BLOQUEO.plusSeconds(1));
        assertFalse(intentos.bloqueado("12345678", "10.0.0.99"));
    }

    @Test
    void muchosFallosDesdeUnaIpLaBloquean() {
        IntentosLogin intentos = new IntentosLogin(new RelojPrueba());
        for (int i = 0; i < IntentosLogin.MAX_FALLOS_IP; i++) {
            intentos.registrarFallo(String.valueOf(10_000_000 + i), "203.0.113.7");
        }
        assertTrue(intentos.bloqueado("99999999", "203.0.113.7"));
        assertFalse(intentos.bloqueado("99999999", "203.0.113.8"));
    }

    @Test
    void unAccesoCorrectoReiniciaElContadorDelDni() {
        IntentosLogin intentos = new IntentosLogin(new RelojPrueba());
        for (int i = 0; i < IntentosLogin.MAX_FALLOS_DNI - 1; i++) {
            intentos.registrarFallo("12345678", "10.0.0.1");
        }
        intentos.registrarExito("12345678");
        intentos.registrarFallo("12345678", "10.0.0.1");
        assertFalse(intentos.bloqueado("12345678", "10.0.0.2"));
    }

    @Test
    void losFallosAntiguosCaducanConLaVentana() {
        RelojPrueba reloj = new RelojPrueba();
        IntentosLogin intentos = new IntentosLogin(reloj);
        for (int i = 0; i < IntentosLogin.MAX_FALLOS_DNI - 1; i++) {
            intentos.registrarFallo("12345678", "10.0.0.1");
        }
        reloj.avanzar(IntentosLogin.VENTANA.plusSeconds(1));
        intentos.registrarFallo("12345678", "10.0.0.1");
        assertFalse(intentos.bloqueado("12345678", "10.0.0.2"));
    }
}
