package com.example.ProyectoDesarrollo.DTO;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Unidades de una entrada o salida de stock por API (siempre mayor que cero). */
public class MovimientoCantidadRequest {

    @NotNull(message = "La cantidad es obligatoria")
    @Min(value = 1, message = "La cantidad debe ser al menos 1")
    @Max(value = 1000000, message = "La cantidad máxima es 1000000")
    private Integer cantidad;

    public MovimientoCantidadRequest() {}

    public Integer getCantidad() { return cantidad; }
    public void setCantidad(Integer cantidad) { this.cantidad = cantidad; }
}
