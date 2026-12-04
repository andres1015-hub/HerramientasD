package com.example.ProyectoDesarrollo;

import com.example.ProyectoDesarrollo.DTO.CrearPaqueteRequest;
import com.example.ProyectoDesarrollo.DTO.DetallePackageResponse;
import com.example.ProyectoDesarrollo.DTO.PaqueteResponse;
import com.example.ProyectoDesarrollo.Exceptions.DatosInvalidosException;
import com.example.ProyectoDesarrollo.Exceptions.ReglaNegocioException;
import com.example.ProyectoDesarrollo.Models.MovimientoStock;
import com.example.ProyectoDesarrollo.Models.Paquete;
import com.example.ProyectoDesarrollo.Models.Producto;
import com.example.ProyectoDesarrollo.Models.Usuario;
import com.example.ProyectoDesarrollo.Repositories.MovimientoStockRepository;
import com.example.ProyectoDesarrollo.Repositories.ProductRepository;
import com.example.ProyectoDesarrollo.Repositories.UsuarioRepository;
import com.example.ProyectoDesarrollo.Services.DetallePackageService;
import com.example.ProyectoDesarrollo.Services.PaqueteService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Ciclo de vida de un pedido: creación, stock, QR, recepción y cancelación. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class FlujoPaqueteTests {

    @Autowired private PaqueteService paqueteService;
    @Autowired private DetallePackageService detalleService;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private MovimientoStockRepository movimientoRepository;

    private Usuario operador;
    private Producto producto;

    @BeforeEach
    void preparar() {
        operador = SoportePruebas.crearUsuario(usuarioRepository, Usuario.Rol.USER, Usuario.Estado.ACTIVO);
        producto = SoportePruebas.crearProducto(productRepository, "Martillo " + operador.getDNI(), 20);
        SoportePruebas.autenticar(operador.getDNI(), "USER");
    }

    @AfterEach
    void limpiar() {
        SoportePruebas.cerrarSesion();
    }

    private static CrearPaqueteRequest pedido(long idProducto, int cantidad) {
        CrearPaqueteRequest.ItemPaquete item = new CrearPaqueteRequest.ItemPaquete();
        item.setIdProducto(idProducto);
        item.setCantidad(cantidad);
        CrearPaqueteRequest request = new CrearPaqueteRequest();
        request.setItems(List.of(item));
        return request;
    }

    private int stockActual() {
        return productRepository.findById(producto.getIdProducto()).orElseThrow().getStock();
    }

    private long movimientosDe(MovimientoStock.Tipo tipo) {
        return movimientoRepository.findAll().stream()
                .filter(m -> m.getTipo() == tipo
                        && m.getProducto().getIdProducto() == producto.getIdProducto())
                .count();
    }

    @Test
    void crearPedidoDescuentaStockYGeneraQr() {
        PaqueteResponse creado = paqueteService.crear(pedido(producto.getIdProducto(), 5), operador.getDNI());

        assertEquals("Enviado", creado.getEstado());
        assertEquals(15, stockActual());
        assertEquals(1, movimientosDe(MovimientoStock.Tipo.PAQUETE));
        assertEquals(1, creado.getDetalles().size());
        assertTrue(!creado.getDetalles().get(0).getCodigoQR().isBlank(), "Cada línea debe tener un código QR");
        assertEquals("Av. Pruebas 123, Lima", creado.getDetalles().get(0).getDireccionEnvio());
    }

    @Test
    void stockInsuficienteRechazaElPedido() {
        long id = producto.getIdProducto();
        assertThrows(ReglaNegocioException.class,
                () -> paqueteService.crear(pedido(id, 21), operador.getDNI()));
        assertEquals(20, stockActual());
    }

    @Test
    void elNumeroDePedidoSeGeneraSoloYEsUnico() {
        PaqueteResponse primero = paqueteService.crear(pedido(producto.getIdProducto(), 1), operador.getDNI());
        PaqueteResponse segundo = paqueteService.crear(pedido(producto.getIdProducto(), 1), operador.getDNI());

        assertTrue(primero.getnPedido().matches("PED-\\d{6,}"), primero.getnPedido());
        assertTrue(segundo.getnPedido().matches("PED-\\d{6,}"), segundo.getnPedido());
        assertNotEquals(primero.getnPedido(), segundo.getnPedido());
        assertEquals(String.format("PED-%06d", primero.getIdPaquete()), primero.getnPedido());

        // El movimiento de stock queda enlazado con el número definitivo, no con el temporal.
        assertTrue(movimientoRepository.findAll().stream()
                .anyMatch(m -> primero.getnPedido().equals(m.getReferencia())));
    }

    @Test
    void recibirPorQrMarcaElPedidoComoRecibido() {
        PaqueteResponse creado = paqueteService.crear(pedido(producto.getIdProducto(), 2), operador.getDNI());
        String codigo = creado.getDetalles().get(0).getCodigoQR();

        DetallePackageResponse leido = detalleService.obtenerPorQR(codigo);
        assertEquals(creado.getIdPaquete(), leido.getIdPaquete());

        PaqueteResponse recibido = paqueteService.cambiarEstado(leido.getIdPaquete(), Paquete.Estado.Recibido);
        assertEquals("Recibido", recibido.getEstado());
        assertEquals(18, stockActual(), "Recibir no debe devolver stock");

        Long idPaquete = creado.getIdPaquete();
        assertThrows(ReglaNegocioException.class,
                () -> paqueteService.cambiarEstado(idPaquete, Paquete.Estado.Cancelado, "Tarde"),
                "Recibido es un estado final");
    }

    @Test
    void cancelarDevuelveElStockYExigeMotivo() {
        PaqueteResponse creado = paqueteService.crear(pedido(producto.getIdProducto(), 4), operador.getDNI());
        assertEquals(16, stockActual());
        Long idPaquete = creado.getIdPaquete();

        assertThrows(DatosInvalidosException.class,
                () -> paqueteService.cambiarEstado(idPaquete, Paquete.Estado.Cancelado, " "));

        PaqueteResponse cancelado = paqueteService.cambiarEstado(idPaquete, Paquete.Estado.Cancelado,
                "Cliente desistió");
        assertEquals("Cancelado", cancelado.getEstado());
        assertEquals("Cliente desistió", cancelado.getMotivoCancelacion());
        assertEquals(20, stockActual());
        assertEquals(1, movimientosDe(MovimientoStock.Tipo.DEVOLUCION));
    }

    @Test
    void proveedorNoPuedeCrearPedidos() {
        Usuario proveedor = SoportePruebas.crearUsuario(usuarioRepository, Usuario.Rol.PROVEEDOR,
                Usuario.Estado.ACTIVO);
        SoportePruebas.autenticar(proveedor.getDNI(), "PROVEEDOR");
        CrearPaqueteRequest request = pedido(producto.getIdProducto(), 1);

        assertThrows(AuthorizationDeniedException.class,
                () -> paqueteService.crear(request, proveedor.getDNI()));
        assertEquals(20, stockActual());
    }
}
