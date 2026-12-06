package com.example.ProyectoDesarrollo.Services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Transactional;
import java.time.Duration;
import java.time.LocalDateTime;
import com.example.ProyectoDesarrollo.Exceptions.DatosInvalidosException;
import com.example.ProyectoDesarrollo.Exceptions.ReglaNegocioException;
import com.example.ProyectoDesarrollo.Models.Idempotencia;
import com.example.ProyectoDesarrollo.Repositories.IdempotenciaRepository;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Gestiona las claves enviadas en la cabecera {@code Idempotency-Key}.
 *
 * <p>La primera petición reserva la clave, ejecuta la operación y guarda la
 * respuesta serializada. Los reintentos con la misma clave y el mismo cuerpo
 * reciben exactamente esa respuesta sin volver a ejecutar la operación.</p>
 */
@Service
@RequiredArgsConstructor
public class IdempotenciaService {

    private static final int MAX_CLAVE = 200;
    /** Tiempo durante el que un reintento con la misma clave recibe la respuesta guardada. */
    static final Duration RETENCION = Duration.ofHours(24);
    private static final Logger log = LoggerFactory.getLogger(IdempotenciaService.class);

    private final IdempotenciaRepository repository;
    private final ObjectMapper objectMapper;

    /** Borra las claves con más de {@link #RETENCION}: sin esto la tabla crecería sin límite. */
    @Scheduled(cron = "${app.idempotencia.limpieza-cron:0 30 3 * * *}")
    @Transactional
    public int limpiarCaducadas() {
        int borradas = repository.borrarCreadasAntesDe(LocalDateTime.now().minus(RETENCION));
        if (borradas > 0) {
            log.info("Limpieza de idempotencia: {} clave(s) caducada(s) eliminada(s)", borradas);
        }
        return borradas;
    }

    /** Resultado de intentar reservar una clave. */
    public record Reserva(boolean nueva, Idempotencia registro) {
    }

    public Reserva reservar(String clave, String endpoint, Object cuerpo) {
        String limpia = normalizarClave(clave);
        String hash = hash(cuerpo);

        Idempotencia existente = repository.findByClave(limpia).orElse(null);
        if (existente != null) {
            return reutilizar(existente, endpoint, hash);
        }

        Idempotencia nueva = new Idempotencia();
        nueva.setClave(limpia);
        nueva.setEndpoint(endpoint);
        nueva.setHashSolicitud(hash);
        nueva.setEstado(Idempotencia.Estado.EN_PROCESO);
        try {
            return new Reserva(true, repository.saveAndFlush(nueva));
        } catch (DataIntegrityViolationException ex) {
            // Otra petición ganó la carrera por la misma clave.
            Idempotencia otra = repository.findByClave(limpia)
                    .orElseThrow(() -> new ReglaNegocioException(
                            "No se pudo registrar la clave de idempotencia"));
            return reutilizar(otra, endpoint, hash);
        }
    }

    public void completar(Idempotencia registro, int codigo, Object respuesta) {
        registro.setEstado(Idempotencia.Estado.COMPLETADA);
        registro.setCodigo(codigo);
        registro.setRespuesta(serializar(respuesta));
        repository.saveAndFlush(registro);
    }

    /** Libera la reserva para permitir reintentar una operación que falló. */
    public void liberar(Idempotencia registro) {
        repository.deleteById(registro.getId());
    }

    public <T> T leerRespuesta(Idempotencia registro, Class<T> tipo) {
        try {
            return objectMapper.readValue(registro.getRespuesta(), tipo);
        } catch (JacksonException ex) {
            throw new ReglaNegocioException(
                    "La respuesta almacenada para esta clave de idempotencia no es válida");
        }
    }

    private Reserva reutilizar(Idempotencia existente, String endpoint, String hash) {
        if (!existente.getEndpoint().equals(endpoint)) {
            throw new ReglaNegocioException(
                    "La clave de idempotencia ya fue usada en otra operación");
        }
        if (!existente.getHashSolicitud().equals(hash)) {
            throw new ReglaNegocioException(
                    "La clave de idempotencia ya fue usada con un cuerpo distinto");
        }
        if (existente.getEstado() == Idempotencia.Estado.EN_PROCESO) {
            throw new ReglaNegocioException(
                    "Hay una operación en curso con esta clave de idempotencia");
        }
        return new Reserva(false, existente);
    }

    private static String normalizarClave(String clave) {
        String limpia = clave == null ? "" : clave.trim();
        if (limpia.isEmpty()) {
            throw new DatosInvalidosException("La cabecera Idempotency-Key no puede estar vacía");
        }
        if (limpia.length() > MAX_CLAVE) {
            throw new DatosInvalidosException(
                    "La cabecera Idempotency-Key no puede superar los " + MAX_CLAVE + " caracteres");
        }
        return limpia;
    }

    private String hash(Object cuerpo) {
        try {
            byte[] json = objectMapper.writeValueAsBytes(cuerpo);
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(json);
            return HexFormat.of().formatHex(digest);
        } catch (JacksonException ex) {
            throw new DatosInvalidosException("El cuerpo de la petición no es válido");
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 no está disponible", ex);
        }
    }

    private String serializar(Object respuesta) {
        try {
            return objectMapper.writeValueAsString(respuesta);
        } catch (JacksonException ex) {
            throw new IllegalStateException("No se pudo serializar la respuesta", ex);
        }
    }
}
