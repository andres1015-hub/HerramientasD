package com.example.ProyectoDesarrollo;

import com.example.ProyectoDesarrollo.DTO.CrearPaqueteRequest;
import com.example.ProyectoDesarrollo.DTO.PaqueteResponse;
import com.example.ProyectoDesarrollo.Exceptions.ReglaNegocioException;
import com.example.ProyectoDesarrollo.Models.Paquete;
import com.example.ProyectoDesarrollo.Models.Producto;
import com.example.ProyectoDesarrollo.Models.Usuario;
import com.example.ProyectoDesarrollo.Repositories.PaqueteRepository;
import com.example.ProyectoDesarrollo.Repositories.ProductRepository;
import com.example.ProyectoDesarrollo.Repositories.UsuarioRepository;
import com.example.ProyectoDesarrollo.Services.PaqueteService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Recepción de pedidos: escanear el QR abre una confirmación (nunca marca solo)
 * y únicamente quien hizo el pedido puede confirmarla.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RecepcionPedidoTests {

    @Autowired private MockMvc mvc;
    @Autowired private PaqueteService paqueteService;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private PaqueteRepository paqueteRepository;

    private Usuario creador;
    private PaqueteResponse pedido;

    @BeforeEach
    void preparar() {
        creador = SoportePruebas.crearUsuario(usuarioRepository, Usuario.Rol.USER, Usuario.Estado.ACTIVO);
        Producto producto = SoportePruebas.crearProducto(productRepository,
                "Alicate " + UUID.randomUUID().toString().substring(0, 8), 10);
        SoportePruebas.autenticar(creador.getDNI(), "USER");
        CrearPaqueteRequest request = new CrearPaqueteRequest();
        request.setItems(List.of(new CrearPaqueteRequest.ItemPaquete(producto.getIdProducto(), 2)));
        pedido = paqueteService.crear(request, creador.getDNI());
        SoportePruebas.cerrarSesion();
    }

    @AfterEach
    void limpiar() {
        SoportePruebas.cerrarSesion();
    }

    private Paquete.Estado estadoActual() {
        return paqueteRepository.findById(pedido.getIdPaquete()).orElseThrow().getEstado();
    }

    @Test
    void unAdministradorNoPuedeConfirmarLaRecepcionDeOtro() {
        SoportePruebas.autenticar(SoportePruebas.dniUnico(), "ADMINISTRADOR");
        Long id = pedido.getIdPaquete();
        assertThrows(ReglaNegocioException.class,
                () -> paqueteService.cambiarEstado(id, Paquete.Estado.Recibido));
        assertEquals(Paquete.Estado.Enviado, estadoActual());

        // Cancelar sí sigue permitido al administrador.
        paqueteService.cambiarEstado(id, Paquete.Estado.Cancelado, "Pedido duplicado");
        assertEquals(Paquete.Estado.Cancelado, estadoActual());
    }

    @Test
    void alEscanearElCreadorVeLaVentanaParaConfirmar() throws Exception {
        mvc.perform(get("/operaciones/paquetes")
                        .param("detalle", String.valueOf(pedido.getIdPaquete()))
                        .param("recepcion", "1")
                        .with(user(creador.getDNI()).roles("USER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-recepcion-dialog")))
                .andExpect(content().string(containsString("Sí, confirmar recepción")));
        assertEquals(Paquete.Estado.Enviado, estadoActual(), "Escanear no debe marcar el pedido");
    }

    @Test
    void otroUsuarioQueEscaneaSoloVeUnAviso() throws Exception {
        mvc.perform(get("/operaciones/paquetes")
                        .param("detalle", String.valueOf(pedido.getIdPaquete()))
                        .param("recepcion", "1")
                        .with(user(SoportePruebas.dniUnico()).roles("ADMINISTRADOR")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Solo quien lo hizo puede confirmar su recepción")))
                .andExpect(content().string(not(containsString("Sí, confirmar recepción"))));
    }

    @Test
    void sinVenirDelQrNoSeAbreLaVentana() throws Exception {
        mvc.perform(get("/operaciones/paquetes")
                        .param("detalle", String.valueOf(pedido.getIdPaquete()))
                        .with(user(creador.getDNI()).roles("USER")))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("data-recepcion-dialog"))));
    }

    @Test
    void confirmarDesdeLaVentanaMarcaElPedidoComoRecibido() throws Exception {
        mvc.perform(post("/operaciones/paquetes/" + pedido.getIdPaquete() + "/estado")
                        .with(user(creador.getDNI()).roles("USER")).with(csrf())
                        .param("estado", "Recibido").param("confirmado", "true"))
                .andExpect(status().is3xxRedirection());
        assertEquals(Paquete.Estado.Recibido, estadoActual());
    }

    @Test
    void laApiExigeConfirmacionExplicitaParaRecibir() throws Exception {
        String codigo = pedido.getDetalles().get(0).getCodigoQR();

        mvc.perform(post("/api/detalle/qr/recibir")
                        .with(user(creador.getDNI()).roles("USER")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigoQR\":\"" + codigo + "\"}"))
                .andExpect(status().isBadRequest());
        assertEquals(Paquete.Estado.Enviado, estadoActual());

        mvc.perform(post("/api/detalle/qr/recibir")
                        .with(user(creador.getDNI()).roles("USER")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigoQR\":\"" + codigo + "\",\"confirmado\":true}"))
                .andExpect(status().isOk());
        assertEquals(Paquete.Estado.Recibido, estadoActual());
    }
}
