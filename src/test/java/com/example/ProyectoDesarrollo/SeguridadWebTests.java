package com.example.ProyectoDesarrollo;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Reglas de acceso por rol, CSRF y cabeceras de seguridad. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SeguridadWebTests {

    @Autowired
    private MockMvc mvc;

    @Test
    void paginasPublicasAccesiblesSinSesion() throws Exception {
        mvc.perform(get("/login")).andExpect(status().isOk());
        mvc.perform(get("/registro")).andExpect(status().isOk());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void sinSesionLaWebRedirigeAlLogin() throws Exception {
        mvc.perform(get("/operaciones/panel"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void unUsuarioNoEntraALasSeccionesDeAdministracion() throws Exception {
        for (String seccion : new String[]{"panel", "usuarios", "movimientos", "auditoria", "gestion-productos"}) {
            mvc.perform(get("/operaciones/" + seccion).with(user("11111111").roles("USER")))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void unProveedorNoUsaElEmpaquetadorNiElEscaner() throws Exception {
        mvc.perform(get("/operaciones/empaquetador").with(user("22222222").roles("PROVEEDOR")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/escaner").with(user("22222222").roles("PROVEEDOR")))
                .andExpect(status().isForbidden());
    }

    @Test
    void laApiExigeTokenCsrfEnEscrituras() throws Exception {
        mvc.perform(post("/api/productos")
                        .with(user("33333333").roles("ADMINISTRADOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void laApiValidaLosDatosAunqueLlevaCsrf() throws Exception {
        mvc.perform(post("/api/productos")
                        .with(user("33333333").roles("ADMINISTRADOR"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void laApiNoSeAbreDesdeLaBarraDeDirecciones() throws Exception {
        mvc.perform(get("/api/productos")
                        .with(user("33333333").roles("ADMINISTRADOR"))
                        .header("Sec-Fetch-Mode", "navigate"))
                .andExpect(status().isForbidden());
    }

    @Test
    void lasRespuestasIncluyenCabecerasDeSeguridad() throws Exception {
        mvc.perform(get("/login"))
                .andExpect(header().exists("Content-Security-Policy"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
    }
}
