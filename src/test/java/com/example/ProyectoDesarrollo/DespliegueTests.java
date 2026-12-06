package com.example.ProyectoDesarrollo;

import com.example.ProyectoDesarrollo.Models.Idempotencia;
import com.example.ProyectoDesarrollo.Repositories.IdempotenciaRepository;
import com.example.ProyectoDesarrollo.Services.IdempotenciaService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;
import java.util.TimeZone;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Comportamientos que importan en producción: login, Swagger, zona horaria y limpieza. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DespliegueTests {

    @Autowired private MockMvc mvc;
    @Autowired private IdempotenciaService idempotenciaService;
    @Autowired private IdempotenciaRepository idempotenciaRepository;

    private void loginFallido(String dni, String ip) throws Exception {
        mvc.perform(post("/login").with(csrf())
                        .with(r -> { r.setRemoteAddr(ip); return r; })
                        .param("dni", dni).param("password", "incorrecta-123"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    void trasCincoFallosElLoginQuedaBloqueado() throws Exception {
        String dni = SoportePruebas.dniUnico();
        for (int i = 0; i < 4; i++) {
            loginFallido(dni, "198.51.100." + i);
        }
        mvc.perform(post("/login").with(csrf())
                        .param("dni", dni).param("password", "incorrecta-123"))
                .andExpect(redirectedUrl("/login?bloqueado"));
        // Mientras dura el bloqueo ni siquiera se comprueba la contraseña.
        mvc.perform(post("/login").with(csrf())
                        .with(r -> { r.setRemoteAddr("198.51.100.200"); return r; })
                        .param("dni", dni).param("password", "otra-cualquiera"))
                .andExpect(redirectedUrl("/login?bloqueado"));
    }

    @Test
    void unFalloAisladoSoloMuestraElErrorNormal() throws Exception {
        mvc.perform(post("/login").with(csrf())
                        .with(r -> { r.setRemoteAddr("192.0.2.10"); return r; })
                        .param("dni", SoportePruebas.dniUnico()).param("password", "incorrecta-123"))
                .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void swaggerEstaApagadoPorDefecto() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isNotFound());
    }

    @Test
    void laZonaHorariaPorDefectoEsLima() {
        TimeZone anterior = TimeZone.getDefault();
        try {
            assertEquals(ZoneId.of("America/Lima"), ProyectoDesarrolloApplication.aplicarZonaHoraria(null));
            assertEquals("America/Lima", TimeZone.getDefault().getID());
            assertEquals(ZoneId.of("UTC"), ProyectoDesarrolloApplication.aplicarZonaHoraria("UTC"));
            assertThrows(IllegalStateException.class,
                    () -> ProyectoDesarrolloApplication.aplicarZonaHoraria("Lima/Inventada"));
        } finally {
            TimeZone.setDefault(anterior);
        }
    }

    @Test
    void laLimpiezaBorraSoloLasClavesDeMasDeUnDia() {
        IdempotenciaService.Reserva vieja = idempotenciaService.reservar(
                "vieja-" + UUID.randomUUID(), "POST /api/paquetes", Map.of("a", 1));
        IdempotenciaService.Reserva nueva = idempotenciaService.reservar(
                "nueva-" + UUID.randomUUID(), "POST /api/paquetes", Map.of("b", 2));

        Idempotencia registroViejo = idempotenciaRepository.findById(vieja.registro().getId()).orElseThrow();
        registroViejo.setCreadoEn(LocalDateTime.now().minusDays(2));
        idempotenciaRepository.saveAndFlush(registroViejo);

        assertTrue(idempotenciaService.limpiarCaducadas() >= 1);
        assertTrue(idempotenciaRepository.findById(vieja.registro().getId()).isEmpty());
        assertTrue(idempotenciaRepository.findById(nueva.registro().getId()).isPresent());
    }
}
