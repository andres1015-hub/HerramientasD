package com.example.ProyectoDesarrollo.Services;

import com.example.ProyectoDesarrollo.DTO.CrearPaqueteRequest;
import com.example.ProyectoDesarrollo.DTO.PaginaResponse;
import com.example.ProyectoDesarrollo.DTO.PaqueteResponse;
import com.example.ProyectoDesarrollo.DTO.PaqueteResumenResponse;
import com.example.ProyectoDesarrollo.DTO.ResumenPaqueteRequest;
import com.example.ProyectoDesarrollo.DTO.ResumenPaqueteResponse;
import com.example.ProyectoDesarrollo.Exceptions.DatosInvalidosException;
import com.example.ProyectoDesarrollo.Exceptions.RecursoNoEncontradoException;
import com.example.ProyectoDesarrollo.Exceptions.ReglaNegocioException;
import com.example.ProyectoDesarrollo.Models.DetallePackage;
import com.example.ProyectoDesarrollo.Models.MovimientoStock;
import com.example.ProyectoDesarrollo.Models.Paquete;
import com.example.ProyectoDesarrollo.Models.Producto;
import com.example.ProyectoDesarrollo.Models.Usuario;
import com.example.ProyectoDesarrollo.Repositories.PaqueteRepository;
import com.example.ProyectoDesarrollo.Repositories.DetallePackageRepository;
import com.example.ProyectoDesarrollo.Repositories.ProductRepository;
import com.example.ProyectoDesarrollo.Repositories.UsuarioRepository;
import com.example.ProyectoDesarrollo.Util.Paginacion;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PaqueteService {

    private static final int MAX_PRODUCTOS_POR_PAQUETE = 50;
    private static final int MAX_UNIDADES_POR_PRODUCTO = 10000;

    private final PaqueteRepository paqueteRepository;
    private final DetallePackageRepository detalleRepository;
    private final ProductRepository productoRepository;
    private final UsuarioRepository usuarioRepository;
    private final MovimientoStockService movimientoService;
    private final AuditoriaService auditoria;
    private final AccesoPaqueteService acceso;

    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'USER')")
    @Transactional
    public PaqueteResponse crear(CrearPaqueteRequest request, String dni) {
        if (dni == null || dni.isBlank()) {
            throw new AuthenticationCredentialsNotFoundException("Debes iniciar sesión para empaquetar");
        }
        if (request == null) {
            throw new DatosInvalidosException("Los datos del paquete son obligatorios");
        }

        Usuario usuario = usuarioRepository.findByDNI(dni)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado"));
        if (usuario.getEstado() != Usuario.Estado.ACTIVO) {
            throw new ReglaNegocioException("La cuenta no está activa y no puede empaquetar");
        }
        String direccionEnvio = validarDireccionEnvio(usuario.getDireccion());

        Map<Long, Integer> cantidades = consolidarItems(request);
        if (cantidades.isEmpty()) {
            throw new DatosInvalidosException("Agrega al menos un producto al paquete");
        }
        if (cantidades.size() > MAX_PRODUCTOS_POR_PAQUETE) {
            throw new DatosInvalidosException("Un paquete no puede contener más de "
                    + MAX_PRODUCTOS_POR_PAQUETE + " productos distintos");
        }

        // El número de pedido se genera a partir del id: primero se guarda el paquete con un
        // marcador temporal único y luego se le asigna el número definitivo (PED-000123).
        Paquete paquete = new Paquete();
        paquete.setnPedido("TMP-" + UUID.randomUUID());
        paquete.setEstado(Paquete.Estado.Enviado);
        paquete.setUsuario(usuario);
        paquete.setFechaCreacion(LocalDateTime.now());
        paquete = paqueteRepository.saveAndFlush(paquete);
        String pedido = generarNumeroPedido(paquete.getIdPaquete());
        paquete.setnPedido(pedido);

        // Bloquear siempre en el mismo orden (id de producto) para evitar deadlocks
        // cuando dos empaquetados afectan los mismos artículos.
        List<Map.Entry<Long, Integer>> bloqueos = cantidades.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .toList();
        for (Map.Entry<Long, Integer> entrada : bloqueos) {
            Producto producto = productoRepository.findByIdForUpdate(entrada.getKey())
                    .orElseThrow(() -> new RecursoNoEncontradoException(
                            "Producto no encontrado: " + entrada.getKey()));

            int cantidad = entrada.getValue();
            if (!producto.isActivo()) {
                throw new ReglaNegocioException("El producto " + producto.getNombre()
                        + " está inactivo y no se puede empaquetar");
            }
            if (producto.getStock() < cantidad) {
                throw new ReglaNegocioException("Stock insuficiente para " + producto.getNombre()
                        + ". Disponible: " + producto.getStock() + ", solicitado: " + cantidad);
            }

            int stockAnterior = producto.getStock();
            producto.setStock(stockAnterior - cantidad);
            movimientoService.registrar(producto, MovimientoStock.Tipo.PAQUETE, cantidad,
                    stockAnterior, producto.getStock(), pedido);

            DetallePackage detalle = new DetallePackage();
            detalle.setPaquete(paquete);
            detalle.setProducto(producto);
            detalle.setCantidad(cantidad);
            detalle.setDireccionEnvio(direccionEnvio);
            paquete.getDetalles().add(detalle);
        }

        Paquete guardado = paqueteRepository.saveAndFlush(paquete);
        auditoria.registrar("PAQUETE_CREADO", "PAQUETE", guardado.getIdPaquete(),
                pedido + " · " + cantidades.size() + " producto(s)");
        return PaqueteResponse.from(guardado);
    }

    /**
     * Número de pedido legible derivado del id (único por definición): PED-000123.
     * Si un pedido antiguo, creado a mano, ya usara ese texto, se añade un sufijo.
     */
    private String generarNumeroPedido(long idPaquete) {
        String base = String.format("PED-%06d", idPaquete);
        String candidato = base;
        for (int intento = 2; paqueteRepository.contarPorPedido(candidato) > 0; intento++) {
            candidato = base + "-" + intento;
        }
        return candidato;
    }

    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'USER', 'PROVEEDOR')")
    @Transactional(readOnly = true)
    public List<PaqueteResponse> listarRecientes() {
        String dni = acceso.dniFiltro();
        List<Paquete> paquetes = dni == null
                ? paqueteRepository.findAllByOrderByIdPaqueteDesc().stream().limit(8).toList()
                : paqueteRepository.findRecientesPorUsuario(dni, PageRequest.of(0, 8));
        return paquetes.stream()
                .map(PaqueteResponse::from)
                .toList();
    }

    /** ¿El usuario con sesión creó este pedido? (decide si puede confirmar la recepción). */
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'USER', 'PROVEEDOR')")
    @Transactional(readOnly = true)
    public boolean esCreador(Long id) {
        return paqueteRepository.findById(id).map(acceso::esCreador).orElse(false);
    }

    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'USER', 'PROVEEDOR')")
    @Transactional(readOnly = true)
    public PaqueteResponse obtenerPorId(Long id) {
        if (id == null || id <= 0) {
            throw new DatosInvalidosException("El identificador del paquete no es válido");
        }
        Paquete paquete = paqueteRepository.findByIdWithRelations(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Paquete no encontrado"));
        acceso.verificarLectura(paquete);
        return PaqueteResponse.from(paquete);
    }

    /**
     * Calcula productos, unidades y total del paquete en armado y valida el stock
     * disponible. Es el mismo cálculo que el empaquetador hacía en el navegador.
     */
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'USER')")
    @Transactional(readOnly = true)
    public ResumenPaqueteResponse calcularResumen(ResumenPaqueteRequest request) {
        ResumenPaqueteResponse resumen = new ResumenPaqueteResponse();
        if (request == null || request.getItems() == null || request.getItems().isEmpty()) {
            return resumen;
        }

        CrearPaqueteRequest comoPaquete = new CrearPaqueteRequest();
        comoPaquete.setItems(request.getItems());
        Map<Long, Integer> cantidades = consolidarItems(comoPaquete);
        if (cantidades.size() > MAX_PRODUCTOS_POR_PAQUETE) {
            throw new DatosInvalidosException("Un paquete no puede contener más de "
                    + MAX_PRODUCTOS_POR_PAQUETE + " productos distintos");
        }

        BigDecimal total = BigDecimal.ZERO;
        int unidades = 0;
        for (Map.Entry<Long, Integer> entrada : cantidades.entrySet()) {
            Producto producto = productoRepository.findById(entrada.getKey())
                    .orElseThrow(() -> new RecursoNoEncontradoException(
                            "Producto no encontrado: " + entrada.getKey()));
            int cantidad = entrada.getValue();
            boolean suficiente = producto.getStock() >= cantidad && producto.isActivo();
            BigDecimal subtotal = redondear(producto.getPrecio()
                    .multiply(BigDecimal.valueOf(cantidad)));

            if (!producto.isActivo()) {
                resumen.setValido(false);
                resumen.getErrores().add("El producto " + producto.getNombre() + " está inactivo");
            } else if (!suficiente) {
                resumen.setValido(false);
                resumen.getErrores().add("Stock insuficiente para " + producto.getNombre()
                        + ". Disponible: " + producto.getStock() + ", solicitado: " + cantidad);
            }
            resumen.getLineas().add(new ResumenPaqueteResponse.Linea(producto.getIdProducto(),
                    producto.getNombre(), cantidad, producto.getStock(), producto.getPrecio(),
                    subtotal, suficiente));
            unidades += cantidad;
            total = total.add(subtotal);
        }
        resumen.setProductos(cantidades.size());
        resumen.setUnidades(unidades);
        resumen.setTotal(redondear(total));
        return resumen;
    }

    /** Atajo sin motivo (sirve para marcar como Recibido). */
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'USER')")
    @Transactional
    public PaqueteResponse cambiarEstado(Long id, Paquete.Estado nuevoEstado) {
        return cambiarEstado(id, nuevoEstado, null);
    }

    /**
     * Enviado -> Recibido o Enviado -> Cancelado. Cancelar exige un motivo y devuelve el stock
     * descontado al crear el paquete (queda registrado como DEVOLUCION). Recibido y Cancelado
     * son estados finales.
     */
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'USER')")
    @Transactional
    public PaqueteResponse cambiarEstado(Long id, Paquete.Estado nuevoEstado, String motivo) {
        if (id == null || id <= 0) {
            throw new DatosInvalidosException("El identificador del paquete no es válido");
        }
        if (nuevoEstado == null) {
            throw new DatosInvalidosException("El estado es obligatorio");
        }
        // Bloqueo pesimista: evita que dos cambios simultáneos (p. ej. dos cancelaciones)
        // lean el mismo estado "Enviado" y devuelvan el stock dos veces.
        Paquete paquete = paqueteRepository.findByIdWithRelationsForUpdate(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Paquete no encontrado"));
        acceso.verificarLectura(paquete);
        // La recepción la confirma quien hizo el pedido (al escanear el QR del paquete),
        // nunca otra persona en su nombre, ni siquiera un administrador.
        if (nuevoEstado == Paquete.Estado.Recibido && !acceso.esCreador(paquete)) {
            throw new ReglaNegocioException("Solo quien hizo el pedido puede confirmar su recepción");
        }

        Paquete.Estado actual = paquete.getEstado();
        if (actual == nuevoEstado) {
            throw new ReglaNegocioException("El paquete ya está en estado " + actual);
        }
        if (actual != Paquete.Estado.Enviado) {
            throw new ReglaNegocioException("Un paquete " + actual
                    + " ya no puede cambiar de estado");
        }
        if (nuevoEstado == Paquete.Estado.Enviado) {
            throw new ReglaNegocioException("Un paquete no puede volver al estado Enviado");
        }

        String motivoLimpio = motivo == null ? "" : motivo.trim();
        if (nuevoEstado == Paquete.Estado.Cancelado) {
            if (motivoLimpio.length() < 3 || motivoLimpio.length() > 255) {
                throw new DatosInvalidosException(
                        "Indica el motivo de la cancelación (entre 3 y 255 caracteres)");
            }
            List<DetallePackage> detalles = paquete.getDetalles().stream()
                    .sorted(Comparator.comparingLong(d -> d.getProducto().getIdProducto()))
                    .toList();
            for (DetallePackage detalle : detalles) {
                Producto producto = productoRepository
                        .findByIdForUpdate(detalle.getProducto().getIdProducto())
                        .orElseThrow(() -> new RecursoNoEncontradoException("Producto no encontrado"));
                int stockAnterior = producto.getStock();
                producto.setStock(stockAnterior + detalle.getCantidad());
                movimientoService.registrar(producto, MovimientoStock.Tipo.DEVOLUCION, detalle.getCantidad(),
                        stockAnterior, producto.getStock(), "Cancelación " + paquete.getnPedido());
            }
            paquete.setMotivoCancelacion(motivoLimpio);
        }
        paquete.setEstado(nuevoEstado);
        paquete.setFechaCambioEstado(LocalDateTime.now());
        Paquete guardado = paqueteRepository.saveAndFlush(paquete);

        auditoria.registrar("PAQUETE_ESTADO", "PAQUETE", guardado.getIdPaquete(),
                guardado.getnPedido() + ": " + actual + " → " + nuevoEstado
                        + (nuevoEstado == Paquete.Estado.Cancelado ? " (" + motivoLimpio + ")" : ""));
        return PaqueteResponse.from(guardado);
    }

    /** Filtros combinables del listado de paquetes; todos opcionales. Reutilizado por el export a CSV. */
    public static Specification<Paquete> especificacion(Paquete.Estado estado, String pedido,
                                                        LocalDate desde, LocalDate hasta) {
        return especificacion(estado, pedido, desde, hasta, null);
    }

    /**
     * Igual que {@link #especificacion(Paquete.Estado, String, LocalDate, LocalDate)} pero
     * limitando el resultado a los paquetes creados por el DNI indicado (null = sin filtro).
     */
    public static Specification<Paquete> especificacion(Paquete.Estado estado, String pedido,
                                                        LocalDate desde, LocalDate hasta,
                                                        String dniUsuario) {
        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            throw new DatosInvalidosException("La fecha inicial no puede ser posterior a la final");
        }
        Specification<Paquete> spec = (root, query, cb) -> cb.conjunction();
        if (estado != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("estado"), estado));
        }
        String texto = pedido == null ? "" : pedido.trim().toLowerCase();
        if (!texto.isEmpty()) {
            String patron = "%" + texto.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
            spec = spec.and((root, query, cb) -> cb.like(cb.lower(root.<String>get("nPedido")), patron, '\\'));
        }
        if (desde != null) {
            LocalDateTime d = desde.atStartOfDay();
            spec = spec.and((root, query, cb) -> cb.greaterThanOrEqualTo(root.<LocalDateTime>get("fechaCreacion"), d));
        }
        if (hasta != null) {
            LocalDateTime h = hasta.plusDays(1).atStartOfDay();
            spec = spec.and((root, query, cb) -> cb.lessThan(root.<LocalDateTime>get("fechaCreacion"), h));
        }
        if (dniUsuario != null && !dniUsuario.isBlank()) {
            spec = spec.and((root, query, cb) ->
                    cb.equal(root.get("usuario").get("DNI"), dniUsuario));
        }
        return spec;
    }

    /** Historial completo de paquetes, del más reciente al más antiguo. */
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'USER', 'PROVEEDOR')")
    @Transactional(readOnly = true)
    public PaginaResponse<PaqueteResumenResponse> buscar(Paquete.Estado estado, String pedido,
                                                         LocalDate desde, LocalDate hasta,
                                                         int pagina, int tamanio) {
        Page<Paquete> resultado = paqueteRepository.findAll(
                especificacion(estado, pedido, desde, hasta, acceso.dniFiltro()),
                Paginacion.de(pagina, tamanio, Sort.by(Sort.Direction.DESC, "idPaquete")));

        List<Long> ids = resultado.getContent().stream().map(Paquete::getIdPaquete).toList();
        Map<Long, Object[]> agregados = new HashMap<>();
        if (!ids.isEmpty()) {
            for (Object[] fila : detalleRepository.agregadosPorPaquetes(ids)) {
                agregados.put(((Number) fila[0]).longValue(), fila);
            }
        }
        List<PaqueteResumenResponse> contenido = resultado.getContent().stream()
                .map(p -> {
                    Object[] a = agregados.get(p.getIdPaquete());
                    long productos = a == null ? 0 : ((Number) a[1]).longValue();
                    long unidades = a == null || a[2] == null ? 0 : ((Number) a[2]).longValue();
                    BigDecimal total = a == null || a[3] == null ? BigDecimal.ZERO : (BigDecimal) a[3];
                    return PaqueteResumenResponse.from(p, productos, unidades, total);
                })
                .toList();
        return new PaginaResponse<>(contenido, resultado.getNumber(), resultado.getSize(),
                resultado.getTotalElements());
    }

    private static String validarDireccionEnvio(String valor) {
        String direccion = valor == null ? "" : valor.trim();
        if (direccion.isEmpty()) {
            throw new DatosInvalidosException(
                    "Registra una dirección de envío en tu cuenta antes de empaquetar");
        }
        if (direccion.length() > 255) {
            throw new DatosInvalidosException("La dirección de envío no puede superar los 255 caracteres");
        }
        return direccion;
    }

    private static BigDecimal redondear(BigDecimal valor) {
        return (valor != null ? valor : BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Une productos repetidos para no crear dos detalles del mismo artículo y
     * para validar el stock una sola vez por producto.
     */
    private Map<Long, Integer> consolidarItems(CrearPaqueteRequest request) {
        Map<Long, Integer> cantidades = new LinkedHashMap<>();
        if (request.getItems() == null) {
            return cantidades;
        }
        for (CrearPaqueteRequest.ItemPaquete item : request.getItems()) {
            if (item == null || item.getIdProducto() == null || item.getCantidad() == null) {
                throw new DatosInvalidosException("Cada producto debe incluir identificador y cantidad");
            }
            if (item.getIdProducto() <= 0) {
                throw new DatosInvalidosException("El identificador del producto no es valido");
            }
            if (item.getCantidad() < 1 || item.getCantidad() > MAX_UNIDADES_POR_PRODUCTO) {
                throw new DatosInvalidosException("La cantidad por producto debe estar entre 1 y "
                        + MAX_UNIDADES_POR_PRODUCTO);
            }
            int acumulado;
            try {
                acumulado = cantidades.merge(item.getIdProducto(), item.getCantidad(), Math::addExact);
            } catch (ArithmeticException ex) {
                throw new DatosInvalidosException("La cantidad acumulada es demasiado grande");
            }
            if (acumulado > MAX_UNIDADES_POR_PRODUCTO) {
                throw new DatosInvalidosException("La cantidad por producto no puede superar "
                        + MAX_UNIDADES_POR_PRODUCTO + " unidades");
            }
        }
        return cantidades;
    }
}
