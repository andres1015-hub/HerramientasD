package com.example.ProyectoDesarrollo.Controllers;

import com.example.ProyectoDesarrollo.DTO.*;
import com.example.ProyectoDesarrollo.Exceptions.DatosInvalidosException;
import com.example.ProyectoDesarrollo.Exceptions.ReglaNegocioException;
import com.example.ProyectoDesarrollo.Exceptions.RecursoNoEncontradoException;
import com.example.ProyectoDesarrollo.Models.MovimientoStock;
import com.example.ProyectoDesarrollo.Models.Paquete;
import com.example.ProyectoDesarrollo.Models.Usuario;
import com.example.ProyectoDesarrollo.Services.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.MultiValueMap;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

import java.security.Principal;
import java.time.LocalDate;
import java.util.*;

/** Adaptadores MVC: formularios HTML y servicios Java existentes. */
@Controller
@RequestMapping("/operaciones")
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class OperacionesWebController {
    private final InventarioService inventario;
    private final UsuarioService usuarios;
    private final PaqueteService paquetes;
    private final MovimientoStockService movimientos;
    private final AuditoriaService auditoria;
    private final ReporteService reportes;

    @Data
    public static class Filtros {
        private String nombre, tipo, busqueda, pedido, estado, rol, accion, entidad, usuario;
        private Boolean activo;
        private boolean stockBajo, recepcion;
        private Long idProducto, editar, detalle;
        @Min(0) private int pagina;
        @Min(1) @Max(100) private int tamanio = 10;
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) private LocalDate desde, hasta;
    }

    @Data
    public static class Linea {
        @NotNull @Positive private Long idProducto;
        @NotNull @Min(0) @Max(10000) private Integer cantidad = 0;
    }

    @Data
    public static class Armado {
        @Valid @Size(max = 500) private List<Linea> lineas = new ArrayList<>();
    }

    @InitBinder("armado")
    public void limitesArmado(org.springframework.web.bind.WebDataBinder binder) {
        binder.setAutoGrowCollectionLimit(500);
    }

    private static boolean admin() {
        return SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMINISTRADOR"));
    }

    private static void administrador() {
        if (!admin()) throw new AccessDeniedException("Se requieren permisos de administración");
    }

    private static <E extends Enum<E>> E opcion(Class<E> tipo, String valor) {
        if (valor == null || valor.isBlank()) return null;
        try { return Enum.valueOf(tipo, valor); }
        catch (IllegalArgumentException ex) { throw new DatosInvalidosException("El filtro seleccionado no es válido"); }
    }

    private static void fechas(Filtros f) {
        if (f.desde != null && f.hasta != null && f.desde.isAfter(f.hasta))
            throw new DatosInvalidosException("La fecha inicial debe ser anterior a la fecha final");
    }

    @GetMapping("/{seccion}")
    public String ver(@PathVariable String seccion, @Valid @ModelAttribute("filtro") Filtros f,
                      @RequestParam MultiValueMap<String, String> parametros, Model model, Principal principal) {
        fechas(f);
        model.addAttribute("seccion", seccion);
        model.addAttribute("esAdmin", admin());
        PaginaResponse<?> pagina = null;
        switch (seccion) {
            case "panel" -> { administrador(); model.addAttribute("resumen", reportes.resumen()); }
            case "productos" -> {
                pagina = inventario.buscarPaginado(f.nombre, f.tipo, f.activo, f.stockBajo, f.pagina, f.tamanio);
                model.addAttribute("tipos", inventario.tipos());
                if (admin()) model.addAttribute("alertas", inventario.productosEnAlerta().size());
            }
            case "gestion-productos" -> {
                administrador();
                model.addAttribute("tipos", inventario.tipos());
                if (f.editar != null) model.addAttribute("edicion", ProductoResponse.from(inventario.obtenerPorId(f.editar)));
            }
            case "usuarios" -> {
                administrador();
                pagina = usuarios.buscarPaginado(f.busqueda, opcion(Usuario.Rol.class, f.rol), opcion(Usuario.Estado.class, f.estado), f.pagina, f.tamanio);
                if (f.editar != null) model.addAttribute("edicion", UsuarioResponse.from(usuarios.obtenerPorId(f.editar)));
            }
            case "paquetes" -> {
                pagina = paquetes.buscar(opcion(Paquete.Estado.class, f.estado), f.pedido, f.desde, f.hasta, f.pagina, f.tamanio);
                if (f.detalle != null) {
                    model.addAttribute("pedidoDetalle", paquetes.obtenerPorId(f.detalle));
                    model.addAttribute("esCreador", paquetes.esCreador(f.detalle));
                    // Llegada desde el QR: se abre la ventana de confirmación de recepción.
                    model.addAttribute("abrirRecepcion", f.recepcion);
                }
            }
            case "movimientos" -> {
                administrador();
                pagina = movimientos.buscar(f.idProducto, opcion(MovimientoStock.Tipo.class, f.tipo), f.desde, f.hasta, f.pagina, f.tamanio);
            }
            case "auditoria" -> {
                administrador();
                pagina = auditoria.buscar(f.accion, f.entidad, f.usuario, f.desde, f.hasta, f.pagina, f.tamanio);
            }
            case "cuenta" -> model.addAttribute("perfil", UsuarioResponse.from(usuarios.obtenerPerfil(principal.getName())));
            case "empaquetador" -> {
                // El servicio de paquetes comprueba el rol operativo también para el acceso a la vista.
                paquetes.listarRecientes();
                var productos = inventario.buscar(f.nombre, f.tipo);
                if (productos.size() > 500) {
                    model.addAttribute("errorOperacion", "Usa el filtro de producto para mostrar hasta 500 artículos por pedido.");
                    if (productos.size() > 500) productos = productos.subList(0, 500);
                }
                model.addAttribute("perfil", UsuarioResponse.from(usuarios.obtenerPerfil(principal.getName())));
                model.addAttribute("productos", productos);
                if (f.detalle != null) model.addAttribute("pedidoDetalle", paquetes.obtenerPorId(f.detalle));
            }
            default -> throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        if (pagina != null) {
            // Una página fuera de rango vuelve a la primera conservando los filtros.
            if (pagina.getContenido().isEmpty() && f.pagina > 0) {
                parametros.set("pagina", "0");
                return "redirect:" + enlace(seccion, parametros);
            }
            model.addAttribute("paginaDatos", pagina);
            parametros.set("pagina", String.valueOf(Math.max(0, f.pagina - 1)));
            model.addAttribute("anterior", enlace(seccion, parametros));
            parametros.set("pagina", String.valueOf(f.pagina + 1));
            model.addAttribute("siguiente", enlace(seccion, parametros));
        }
        model.addAttribute("titulo", switch (seccion) {
            case "panel" -> "Panel general";
            case "productos" -> "Catálogo de productos";
            case "gestion-productos" -> "Gestión de productos";
            case "usuarios" -> "Equipo y accesos";
            case "paquetes" -> "Historial de paquetes";
            case "movimientos" -> "Movimientos de inventario";
            case "auditoria" -> "Auditoría de operaciones";
            case "cuenta" -> "Mi cuenta";
            default -> "Empaquetador";
        });
        model.addAttribute("subtitulo", switch (seccion) {
            case "panel" -> "Este es el pulso de tu operación hoy.";
            case "productos" -> "Controla existencias, estados y disponibilidad desde un solo lugar.";
            case "gestion-productos" -> "Completa los datos y revisa la vista previa antes de guardar.";
            case "usuarios" -> "Administra las personas, sus roles y el acceso al sistema.";
            case "paquetes" -> "Revisa pedidos enviados, entregas y direcciones asociadas.";
            case "movimientos" -> "Sigue los cambios de inventario por producto y fecha.";
            case "auditoria" -> "Consulta la actividad registrada para cada operación.";
            case "cuenta" -> "Gestiona tus datos, seguridad y dirección de envío.";
            default -> "Elige productos, revisa el total y genera los códigos QR del pedido.";
        });
        model.addAttribute("heroAccion", switch (seccion) {
            case "panel" -> "Preparar pedido";
            case "productos" -> "Nuevo producto";
            case "gestion-productos" -> "Abrir catálogo";
            case "paquetes" -> "Exportar CSV";
            case "movimientos" -> "Exportar CSV";
            default -> null;
        });
        model.addAttribute("heroAccionUrl", switch (seccion) {
            case "panel" -> "/operaciones/empaquetador";
            case "productos" -> "/operaciones/gestion-productos";
            case "gestion-productos" -> "/operaciones/productos";
            case "paquetes" -> "/operaciones/exportar/paquetes.csv";
            case "movimientos" -> "/operaciones/exportar/movimientos.csv";
            default -> null;
        });
        return "operaciones";
    }

    private static String enlace(String seccion, MultiValueMap<String, String> parametros) {
        return UriComponentsBuilder.fromPath("/operaciones/" + seccion).queryParams(parametros).build().encode().toUriString();
    }

    private String guardar(BindingResult validacion, Runnable accion, RedirectAttributes flash, String destino) {
        if (validacion != null && validacion.hasErrors()) {
            flash.addFlashAttribute("errorOperacion", validacion.getAllErrors().stream()
                    .map(e -> e.getDefaultMessage()).reduce((a, b) -> a + ". " + b).orElse("Revisa los datos"));
        } else {
            try { accion.run(); flash.addFlashAttribute("exitoOperacion", "Operación completada correctamente."); }
            catch (DatosInvalidosException | ReglaNegocioException | RecursoNoEncontradoException ex) {
                flash.addFlashAttribute("errorOperacion", ex.getMessage());
            }
        }
        return "redirect:/operaciones/" + destino;
    }

    @PostMapping("/productos/crear") @PreAuthorize("hasRole('ADMINISTRADOR')")
    public String crearProducto(@Valid @ModelAttribute ProductoRequest datos, BindingResult v, RedirectAttributes flash) {
        return guardar(v, () -> inventario.crear(datos), flash, v.hasErrors() ? "gestion-productos" : "productos");
    }

    @PostMapping("/productos/{id}/editar") @PreAuthorize("hasRole('ADMINISTRADOR')")
    public String editarProducto(@PathVariable Long id, @Valid @ModelAttribute ProductoActualizarRequest datos, BindingResult v, RedirectAttributes flash) {
        return guardar(v, () -> inventario.actualizar(id, datos), flash, "gestion-productos?editar=" + id);
    }

    @PostMapping("/productos/{id}/activo") @PreAuthorize("hasRole('ADMINISTRADOR')")
    public String activo(@PathVariable Long id, @RequestParam boolean activo, @RequestParam(defaultValue = "false") boolean confirmado, RedirectAttributes flash) {
        return guardar(null, () -> { confirmar(confirmado); inventario.cambiarActivo(id, activo); }, flash, "gestion-productos?editar=" + id);
    }

    @PostMapping("/productos/{id}/movimiento") @PreAuthorize("hasRole('ADMINISTRADOR')")
    public String movimiento(@PathVariable Long id, @RequestParam String operacion,
                             @Valid @ModelAttribute MovimientoStockRequest datos, BindingResult v, RedirectAttributes flash) {
        return guardar(v, () -> {
            switch (operacion) {
                case "ENTRADA" -> inventario.registrarEntrada(id, datos.getCantidad());
                case "SALIDA" -> inventario.registrarSalida(id, datos.getCantidad());
                case "AJUSTE" -> inventario.ajustarStock(id, datos.getCantidad());
                default -> throw new DatosInvalidosException("Selecciona un movimiento válido");
            }
        }, flash, "gestion-productos?editar=" + id);
    }

    @PostMapping("/usuarios/crear") @PreAuthorize("hasRole('ADMINISTRADOR')")
    public String crearUsuario(@Valid @ModelAttribute UsuarioCrearRequest datos, BindingResult v, RedirectAttributes flash) {
        return guardar(v, () -> usuarios.crearPorAdmin(datos), flash, "usuarios");
    }

    @PostMapping("/usuarios/{id}/editar") @PreAuthorize("hasRole('ADMINISTRADOR')")
    public String editarUsuario(@PathVariable Long id, @Valid @ModelAttribute UsuarioActualizarRequest datos, BindingResult v, Principal p, RedirectAttributes flash) {
        return guardar(v, () -> usuarios.actualizar(id, datos, p.getName()), flash, "usuarios?editar=" + id);
    }

    @PostMapping("/usuarios/{id}/password") @PreAuthorize("hasRole('ADMINISTRADOR')")
    public String password(@PathVariable Long id, @Valid @ModelAttribute ResetPasswordRequest datos, BindingResult v,
                           @RequestParam String confirmacion, @RequestParam(defaultValue = "false") boolean confirmado, RedirectAttributes flash) {
        return guardar(v, () -> { confirmar(confirmado); if (!Objects.equals(datos.getPasswordNueva(), confirmacion)) throw new DatosInvalidosException("Las contraseñas no coinciden"); usuarios.resetearPassword(id, datos.getPasswordNueva()); }, flash, "usuarios?editar=" + id);
    }

    @PostMapping("/usuarios/{id}/estado") @PreAuthorize("hasRole('ADMINISTRADOR')")
    public String estadoUsuario(@PathVariable Long id, @Valid @ModelAttribute CambiarEstadoUsuarioRequest datos, BindingResult v,
                                @RequestParam(defaultValue = "false") boolean confirmado, Principal p, RedirectAttributes flash) {
        return guardar(v, () -> { confirmar(confirmado); usuarios.cambiarEstado(id, datos.getEstado(), p.getName()); }, flash, "usuarios");
    }

    @PostMapping("/cuenta")
    public String cuenta(@Valid @ModelAttribute PerfilActualizarRequest datos, BindingResult v, Principal p, RedirectAttributes flash) {
        return guardar(v, () -> usuarios.actualizarPerfil(p.getName(), datos), flash, "cuenta");
    }

    @PostMapping("/paquetes/{id}/estado") @PreAuthorize("hasAnyRole('ADMINISTRADOR','USER')")
    public String estadoPaquete(@PathVariable Long id, @Valid @ModelAttribute CambiarEstadoPaqueteRequest datos, BindingResult v,
                                @RequestParam(defaultValue = "false") boolean confirmado, RedirectAttributes flash) {
        String destino = guardar(v, () -> { confirmar(confirmado); paquetes.cambiarEstado(id, datos.getEstado(), datos.getMotivo()); }, flash, "paquetes?detalle=" + id);
        if (datos.getEstado() == Paquete.Estado.Recibido && flash.getFlashAttributes().containsKey("exitoOperacion")) {
            flash.addFlashAttribute("exitoOperacion", "Recepción confirmada. ¡Gracias!");
        }
        return destino;
    }

    @PostMapping("/empaquetador") @PreAuthorize("hasAnyRole('ADMINISTRADOR','USER')")
    public String empaquetar(@Valid @ModelAttribute Armado datos, BindingResult v, Principal p, RedirectAttributes flash) {
        final PaqueteResponse[] creado = {null};
        String resultado = guardar(v, () -> {
            CrearPaqueteRequest request = new CrearPaqueteRequest();
            for (Linea l : datos.getLineas()) if (l.getCantidad() > 0) request.getItems().add(new CrearPaqueteRequest.ItemPaquete(l.getIdProducto(), l.getCantidad()));
            creado[0] = paquetes.crear(request, p.getName());
        }, flash, "empaquetador");
        if (creado[0] == null) return resultado;
        flash.addFlashAttribute("exitoOperacion", "Pedido " + creado[0].getnPedido() + " creado correctamente.");
        return "redirect:/operaciones/paquetes?detalle=" + creado[0].getIdPaquete();
    }

    private static void confirmar(boolean valor) { if (!valor) throw new DatosInvalidosException("Confirma la operación antes de continuar"); }

    @GetMapping("/exportar/{archivo}") @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ResponseEntity<byte[]> exportar(@PathVariable String archivo, @Valid @ModelAttribute Filtros f) {
        fechas(f);
        byte[] contenido = switch (archivo) {
            case "productos.csv" -> reportes.productosCsv();
            case "paquetes.csv" -> reportes.paquetesCsv(opcion(Paquete.Estado.class, f.estado), f.pedido, f.desde, f.hasta);
            case "movimientos.csv" -> reportes.movimientosCsv(f.idProducto, opcion(MovimientoStock.Tipo.class, f.tipo), f.desde, f.hasta);
            default -> throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        };
        return ResponseEntity.ok().contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + archivo + "\"").body(contenido);
    }

}
