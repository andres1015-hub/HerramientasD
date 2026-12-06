package com.example.ProyectoDesarrollo;

import com.example.ProyectoDesarrollo.DTO.CrearPaqueteRequest;
import com.example.ProyectoDesarrollo.DTO.PaqueteResponse;
import com.example.ProyectoDesarrollo.Models.Producto;
import com.example.ProyectoDesarrollo.Models.Usuario;
import com.example.ProyectoDesarrollo.Repositories.ProductRepository;
import com.example.ProyectoDesarrollo.Repositories.UsuarioRepository;
import com.example.ProyectoDesarrollo.Services.PaqueteService;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * El QR del pedido debe contener la URL pública completa, para que la cámara normal
 * del móvil pueda abrirlo (no solo el escáner de la app).
 */
@SpringBootTest(properties = "app.url-publica=https://herramientas.ejemplo.com/")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class QrPedidoTests {

    @Autowired private MockMvc mvc;
    @Autowired private PaqueteService paqueteService;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private ProductRepository productRepository;

    @AfterEach
    void limpiar() {
        SoportePruebas.cerrarSesion();
    }

    @Test
    void elQrDelPedidoContieneLaUrlPublicaCompleta() throws Exception {
        Usuario operador = SoportePruebas.crearUsuario(usuarioRepository, Usuario.Rol.USER, Usuario.Estado.ACTIVO);
        Producto producto = SoportePruebas.crearProducto(productRepository,
                "Llave " + UUID.randomUUID().toString().substring(0, 8), 5);
        SoportePruebas.autenticar(operador.getDNI(), "USER");

        CrearPaqueteRequest request = new CrearPaqueteRequest();
        request.setItems(List.of(new CrearPaqueteRequest.ItemPaquete(producto.getIdProducto(), 1)));
        PaqueteResponse pedido = paqueteService.crear(request, operador.getDNI());
        long idDetalle = pedido.getDetalles().get(0).getIdDetalles();
        SoportePruebas.cerrarSesion();

        byte[] png = mvc.perform(get("/api/detalle/" + idDetalle + "/qr")
                        .with(user(operador.getDNI()).roles("USER"))
                        .header("Sec-Fetch-Mode", "no-cors"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andReturn().getResponse().getContentAsByteArray();

        BufferedImage imagen = ImageIO.read(new ByteArrayInputStream(png));
        String texto = new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(
                new BufferedImageLuminanceSource(imagen)))).getText();

        assertEquals("https://herramientas.ejemplo.com/operaciones/paquetes?detalle=" + pedido.getIdPaquete() + "&recepcion=1", texto);
    }
}
