package com.example.ProyectoDesarrollo;

import com.example.ProyectoDesarrollo.Exceptions.ReglaNegocioException;
import com.example.ProyectoDesarrollo.Services.IdempotenciaService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
class IdempotenciaServiceTests {

    @Autowired
    private IdempotenciaService idempotenciaService;

    @Test
    void devuelveLaRespuestaGuardadaEnUnReintento() {
        String clave = "test-" + UUID.randomUUID();
        Map<String, Object> cuerpo = Map.of("pedido", "PED-IDEMP-1");

        IdempotenciaService.Reserva primera =
                idempotenciaService.reservar(clave, "POST /api/paquetes", cuerpo);
        assertTrue(primera.nueva());

        idempotenciaService.completar(primera.registro(), 201,
                Map.of("idPaquete", 7, "nPedido", "PED-IDEMP-1"));

        IdempotenciaService.Reserva reintento =
                idempotenciaService.reservar(clave, "POST /api/paquetes", cuerpo);
        assertFalse(reintento.nueva());
        assertEquals(201, reintento.registro().getCodigo());

        Map<?, ?> respuesta = idempotenciaService.leerRespuesta(reintento.registro(), Map.class);
        assertEquals("PED-IDEMP-1", respuesta.get("nPedido"));
    }

    @Test
    void rechazaLaMismaClaveConOtroCuerpo() {
        String clave = "test-" + UUID.randomUUID();
        idempotenciaService.reservar(clave, "POST /api/paquetes", Map.of("pedido", "PED-A"));

        assertThrows(ReglaNegocioException.class,
                () -> idempotenciaService.reservar(clave, "POST /api/paquetes", Map.of("pedido", "PED-B")));
    }
}
