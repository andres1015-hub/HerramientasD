package com.example.ProyectoDesarrollo.Models;
import jakarta.persistence.*;
import org.hibernate.annotations.BatchSize;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Entity
@BatchSize(size = 50)
@Table(name="Producto")
public class Producto {


    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name="id_producto", nullable = false)
    private long idProducto;
    @Column(name="nombre",nullable = false,length = 50)
    private String nombre;
    @Column(name="stock",nullable = false,length = 30)
    private int stock;
    @Column(name="tipo",nullable = false,length = 30)
    private String tipo;
    @Column(name = "precio", nullable = false, precision = 12, scale = 2)
    private BigDecimal precio;

    /** false = producto retirado del catálogo (baja lógica; conserva su historial). */
    @Column(name = "activo", nullable = false, columnDefinition = "boolean default true")
    private boolean activo = true;

    /** Umbral propio de alerta de stock bajo. */
    @Column(name = "stock_minimo", nullable = false, columnDefinition = "integer default 5")
    private int stockMinimo = 5;

    @OneToMany(mappedBy = "producto")
    private List<DetallePackage>detalles=new ArrayList<>();

    public Producto() {
    }

    public Producto(long idProducto, String nombre, int stock, String tipo, BigDecimal precio, List<DetallePackage> detalles) {
        this.idProducto = idProducto;
        this.nombre = nombre;
        this.stock = stock;
        this.tipo = tipo;
        this.precio = precio;
        this.detalles = detalles;
    }

    public long getIdProducto() {
        return idProducto;
    }

    public void setIdProducto(long idProducto) {
        this.idProducto = idProducto;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public int getStock() {
        return stock;
    }

    public void setStock(int stock) {
        this.stock = stock;
    }

    public String getTipo() {
        return tipo;
    }

    public void setTipo(String tipo) {
        this.tipo = tipo;
    }

    public BigDecimal getPrecio() {
        return precio;
    }

    public void setPrecio(BigDecimal precio) {
        this.precio = precio;
    }

    public List<DetallePackage> getDetalles() {
        return detalles;
    }

    public void setDetalles(List<DetallePackage> detalles) {
        this.detalles = detalles;
    }

    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }

    public int getStockMinimo() { return stockMinimo; }
    public void setStockMinimo(int stockMinimo) { this.stockMinimo = stockMinimo; }
}
