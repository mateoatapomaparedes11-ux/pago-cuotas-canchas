package com.canchas.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Representa un deporte y sus reglas de tarifa y aforo almacenadas en base de datos.
 */
public class Deporte {

    private Long id;
    private String nombre;
    private BigDecimal tarifaHora;
    private int minParticipantes;
    private int maxParticipantes;
    private boolean activo;
    private LocalDateTime creadoEn;

    public Deporte() {
        this.activo = true;
    }

    public Deporte(Long id, String nombre, BigDecimal tarifaHora,
                   int minParticipantes, int maxParticipantes,
                   boolean activo, LocalDateTime creadoEn) {
        this.id = id;
        this.nombre = nombre;
        this.tarifaHora = tarifaHora;
        this.minParticipantes = minParticipantes;
        this.maxParticipantes = maxParticipantes;
        this.activo = activo;
        this.creadoEn = creadoEn;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public BigDecimal getTarifaHora() {
        return tarifaHora;
    }

    public void setTarifaHora(BigDecimal tarifaHora) {
        this.tarifaHora = tarifaHora;
    }

    public int getMinParticipantes() {
        return minParticipantes;
    }

    public void setMinParticipantes(int minParticipantes) {
        this.minParticipantes = minParticipantes;
    }

    public int getMaxParticipantes() {
        return maxParticipantes;
    }

    public void setMaxParticipantes(int maxParticipantes) {
        this.maxParticipantes = maxParticipantes;
    }

    public boolean isActivo() {
        return activo;
    }

    public void setActivo(boolean activo) {
        this.activo = activo;
    }

    public LocalDateTime getCreadoEn() {
        return creadoEn;
    }

    public void setCreadoEn(LocalDateTime creadoEn) {
        this.creadoEn = creadoEn;
    }

    public boolean admiteCantidadParticipantes(int cantidad) {
        return cantidad >= minParticipantes && cantidad <= maxParticipantes;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Deporte other)) return false;
        return Objects.equals(id, other.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }

    @Override
    public String toString() {
        return "Deporte{id=%d, nombre='%s', tarifaHora=%s, min=%d, max=%d, activo=%s}"
                .formatted(id, nombre, tarifaHora, minParticipantes, maxParticipantes, activo);
    }
}
