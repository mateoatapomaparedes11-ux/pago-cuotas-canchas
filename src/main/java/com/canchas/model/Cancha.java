package com.canchas.model;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Representa una cancha deportiva vinculada a un deporte específico.
 */
public class Cancha {

    private Long id;
    private Long deporteId;
    private String nombre;
    private String ubicacion;
    private EstadoCancha estado;
    private LocalDateTime creadoEn;

    public Cancha() {
        this.estado = EstadoCancha.DISPONIBLE;
    }

    public Cancha(Long id, Long deporteId, String nombre, String ubicacion,
                  EstadoCancha estado, LocalDateTime creadoEn) {
        this.id = id;
        this.deporteId = deporteId;
        this.nombre = nombre;
        this.ubicacion = ubicacion;
        this.estado = estado;
        this.creadoEn = creadoEn;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getDeporteId() {
        return deporteId;
    }

    public void setDeporteId(Long deporteId) {
        this.deporteId = deporteId;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getUbicacion() {
        return ubicacion;
    }

    public void setUbicacion(String ubicacion) {
        this.ubicacion = ubicacion;
    }

    public EstadoCancha getEstado() {
        return estado;
    }

    public void setEstado(EstadoCancha estado) {
        this.estado = estado;
    }

    public LocalDateTime getCreadoEn() {
        return creadoEn;
    }

    public void setCreadoEn(LocalDateTime creadoEn) {
        this.creadoEn = creadoEn;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Cancha other)) return false;
        return Objects.equals(id, other.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }

    @Override
    public String toString() {
        return "Cancha{id=%d, deporteId=%d, nombre='%s', ubicacion='%s', estado=%s}"
                .formatted(id, deporteId, nombre, ubicacion, estado);
    }
}
