package com.example.ProyectoDesarrollo;

import com.example.ProyectoDesarrollo.DTO.ProductoRequest;
import com.example.ProyectoDesarrollo.Exceptions.ReglaNegocioException;
import com.example.ProyectoDesarrollo.Models.MovimientoStock;
import com.example.ProyectoDesarrollo.Models.Producto;
import com.example.ProyectoDesarrollo.Repositories.MovimientoStockRepository;
import com.example.ProyectoDesarrollo.Repositories.ProductRepository;
import com.example.ProyectoDesarrollo.Services.InventarioService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Movimientos de stock y reglas del catálogo. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class InventarioServiceTests {

    @Autowired private InventarioService inventario;
    @Autowired private ProductRepository productRepository;
    @Autowired private MovimientoStockRepository movimientoRepository;

    private Producto producto;

    @BeforeEach
    void preparar() {
        producto = SoportePruebas.crearProducto(productRepository, "Taladro " + UUID.randomUUID().toString().substring(0, 8), 10);
        SoportePruebas.autenticar(SoportePruebas.dniUnico(), "ADMINISTRADOR");
    }

    @AfterEach
    void limpiar() {
        SoportePruebas.cerrarSesion();
    }

    private long movimientos(MovimientoStock.Tipo tipo, long idProducto) {
        return movimientoRepository.findAll().stream()
                .filter(m -> m.getTipo() == tipo && m.getProducto().getIdProducto() == idProducto)
                .count();
    }

    @Test
    void entradaYSalidaActualizanElStockYDejanRastro() {
        assertEquals(15, inventario.registrarEntrada(producto.getIdProducto(), 5));
        assertEquals(12, inventario.registrarSalida(producto.getIdProducto(), 3));
        assertEquals(1, movimientos(MovimientoStock.Tipo.ENTRADA, producto.getIdProducto()));
        assertEquals(1, movimientos(MovimientoStock.Tipo.SALIDA, producto.getIdProducto()));
    }

    @Test
    void noSePuedeSacarMasStockDelDisponible() {
        Long id = producto.getIdProducto();
        assertThrows(ReglaNegocioException.class, () -> inventario.registrarSalida(id, 11));
        assertEquals(10, inventario.obtenerStock(id));
    }

    @Test
    void productoInactivoNoAdmiteMovimientos() {
        inventario.cambiarActivo(producto.getIdProducto(), false);
        Long id = producto.getIdProducto();
        assertThrows(ReglaNegocioException.class, () -> inventario.registrarEntrada(id, 1));
    }

    @Test
    void ajusteFijaElStockYRegistraLaDiferencia() {
        assertEquals(4, inventario.ajustarStock(producto.getIdProducto(), 4));
        assertEquals(1, movimientos(MovimientoStock.Tipo.AJUSTE, producto.getIdProducto()));
    }

    @Test
    void soloElAdministradorPuedeAjustarStock() {
        SoportePruebas.autenticar(SoportePruebas.dniUnico(), "USER");
        Long id = producto.getIdProducto();
        assertThrows(AuthorizationDeniedException.class, () -> inventario.ajustarStock(id, 1));
    }

    @Test
    void crearProductoRegistraStockInicialYRechazaNombresRepetidos() {
        String nombre = "Sierra " + UUID.randomUUID().toString().substring(0, 8);
        ProductoRequest datos = new ProductoRequest();
        datos.setNombre(nombre);
        datos.setTipo("Herramientas");
        datos.setStock(7);
        datos.setPrecio(19.90);

        Producto creado = inventario.crear(datos);
        assertEquals(7, creado.getStock());
        assertEquals(1, movimientos(MovimientoStock.Tipo.INICIAL, creado.getIdProducto()));

        ProductoRequest repetido = new ProductoRequest();
        repetido.setNombre(nombre.toUpperCase());
        repetido.setTipo("Herramientas");
        repetido.setStock(1);
        repetido.setPrecio(5.0);
        assertThrows(ReglaNegocioException.class, () -> inventario.crear(repetido));
    }
}
