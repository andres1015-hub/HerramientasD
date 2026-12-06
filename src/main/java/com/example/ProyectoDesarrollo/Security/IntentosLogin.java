package com.example.ProyectoDesarrollo.Security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Frena los ataques de fuerza bruta contra el login.
 * <ul>
 *     <li>Por DNI: {@value #MAX_FALLOS_DNI} fallos dentro de la ventana bloquean esa cuenta.</li>
 *     <li>Por IP: {@value #MAX_FALLOS_IP} fallos dentro de la ventana bloquean esa dirección
 *     (frena a quien prueba muchos DNI distintos).</li>
 * </ul>
 * El bloqueo dura {@link #BLOQUEO}. Los contadores viven en memoria: se reinician al
 * reiniciar la aplicación, suficiente para una sola instancia.
 */
@Component
public class IntentosLogin {

    private static final Logger log = LoggerFactory.getLogger(IntentosLogin.class);

    static final int MAX_FALLOS_DNI = 5;
    static final int MAX_FALLOS_IP = 20;
    static final Duration VENTANA = Duration.ofMinutes(15);
    static final Duration BLOQUEO = Duration.ofMinutes(15);
    private static final int MAX_ENTRADAS = 10_000;

    private final Map<String, Registro> registros = new ConcurrentHashMap<>();
    private final Clock reloj;

    @Autowired
    public IntentosLogin() {
        this(Clock.systemUTC());
    }

    IntentosLogin(Clock reloj) {
        this.reloj = reloj;
    }

    /** ¿Está bloqueado el intento de este DNI desde esta IP? */
    public boolean bloqueado(String dni, String ip) {
        Instant ahora = reloj.instant();
        return estaBloqueado(claveDni(dni), ahora) || estaBloqueado(claveIp(ip), ahora);
    }

    public void registrarFallo(String dni, String ip) {
        Instant ahora = reloj.instant();
        limpiarSiHaceFalta(ahora);
        if (sumar(claveDni(dni), MAX_FALLOS_DNI, ahora)) {
            log.warn("Login bloqueado {} min para un DNI tras {} intentos fallidos",
                    BLOQUEO.toMinutes(), MAX_FALLOS_DNI);
        }
        if (sumar(claveIp(ip), MAX_FALLOS_IP, ahora)) {
            log.warn("Login bloqueado {} min para la IP {} tras {} intentos fallidos",
                    BLOQUEO.toMinutes(), ip, MAX_FALLOS_IP);
        }
    }

    /** Un acceso correcto borra los fallos de esa cuenta (los de la IP caducan solos). */
    public void registrarExito(String dni) {
        String clave = claveDni(dni);
        if (clave != null) {
            registros.remove(clave);
        }
    }

    private boolean estaBloqueado(String clave, Instant ahora) {
        if (clave == null) {
            return false;
        }
        Registro r = registros.get(clave);
        return r != null && r.bloqueadoHasta != null && ahora.isBefore(r.bloqueadoHasta);
    }

    /** Suma un fallo; devuelve true si con este fallo la clave queda bloqueada. */
    private boolean sumar(String clave, int maximo, Instant ahora) {
        if (clave == null) {
            return false;
        }
        boolean[] recienBloqueado = {false};
        registros.compute(clave, (k, r) -> {
            if (r == null || ahora.isAfter(r.inicioVentana.plus(VENTANA))
                    || (r.bloqueadoHasta != null && !ahora.isBefore(r.bloqueadoHasta))) {
                r = new Registro(ahora);
            }
            r.fallos++;
            if (r.fallos >= maximo && r.bloqueadoHasta == null) {
                r.bloqueadoHasta = ahora.plus(BLOQUEO);
                recienBloqueado[0] = true;
            }
            return r;
        });
        return recienBloqueado[0];
    }

    private void limpiarSiHaceFalta(Instant ahora) {
        if (registros.size() < MAX_ENTRADAS) {
            return;
        }
        registros.entrySet().removeIf(e -> {
            Registro r = e.getValue();
            Instant fin = r.bloqueadoHasta != null ? r.bloqueadoHasta : r.inicioVentana.plus(VENTANA);
            return !ahora.isBefore(fin);
        });
    }

    private static String claveDni(String dni) {
        if (dni == null || dni.isBlank()) {
            return null;
        }
        String limpio = dni.trim();
        return "dni:" + (limpio.length() > 20 ? limpio.substring(0, 20) : limpio);
    }

    private static String claveIp(String ip) {
        return ip == null || ip.isBlank() ? null : "ip:" + ip.trim();
    }

    private static final class Registro {
        private final Instant inicioVentana;
        private int fallos;
        private Instant bloqueadoHasta;

        private Registro(Instant inicioVentana) {
            this.inicioVentana = inicioVentana;
        }
    }
}
