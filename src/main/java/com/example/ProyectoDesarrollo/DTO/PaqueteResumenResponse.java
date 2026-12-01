package com.example.ProyectoDesarrollo.DTO;

import com.example.ProyectoDesarrollo.Models.Paquete;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Fila del listado de paquetes (sin el detalle de cada artículo). */
public class PaqueteResumenResponse {

    private Long idPaquete;

    @JsonProperty("nPedido")
    private String nPedido;

    private String estado;
    private String nombreUsuario;
    private String apellidoUsuario;
    private LocalDateTime fechaCreacion;
    private LocalDateTime fechaCambioEstado;
    private String motivoCancelacion;
    private int productos;
    private int totalUnidades;
    private BigDecimal total = BigDecimal.ZERO;

    /**
     * Construye la fila con los agregados calculados en la base de datos, evitando
     * cargar los detalles de cada paquete (N+1) durante la paginación.
     */
    public static PaqueteResumenResponse from(Paquete p, long productos, long totalUnidades, BigDecimal total) {
        PaqueteResumenResponse dto = new PaqueteResumenResponse();
        dto.idPaquete = p.getIdPaquete();
        dto.nPedido = p.getnPedido();
        dto.estado = p.getEstado() != null ? p.getEstado().name() : null;
        if (p.getUsuario() != null) {
            dto.nombreUsuario = p.getUsuario().getNombre();
            dto.apellidoUsuario = p.getUsuario().getApelllido();
        }
        dto.fechaCreacion = p.getFechaCreacion();
        dto.fechaCambioEstado = p.getFechaCambioEstado();
        dto.motivoCancelacion = p.getMotivoCancelacion();
        dto.productos = (int) productos;
        dto.totalUnidades = (int) totalUnidades;
        dto.total = total != null ? total : BigDecimal.ZERO;
        return dto;
    }

    public Long getIdPaquete() { return idPaquete; }
    public String getnPedido() { return nPedido; }
    public String getEstado() { return estado; }
    public String getNombreUsuario() { return nombreUsuario; }
    public String getApellidoUsuario() { return apellidoUsuario; }
    public LocalDateTime getFechaCreacion() { return fechaCreacion; }
    public LocalDateTime getFechaCambioEstado() { return fechaCambioEstado; }
    public String getMotivoCancelacion() { return motivoCancelacion; }
    public int getProductos() { return productos; }
    public int getTotalUnidades() { return totalUnidades; }
    public BigDecimal getTotal() { return total; }
}
