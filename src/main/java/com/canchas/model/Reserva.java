package com.canchas.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Objects;

/**
 * Representa una reserva de cancha realizada por un organizador para una fecha y franja horaria.
 */
public class Reserva {

    private Long id;
    private Long canchaId;
    private Long organizadorId;
    private LocalDate fecha;
    private LocalTime horaInicio;
    private LocalTime horaFin;
    private BigDecimal horasDuracion;
    private int cantidadParticipantes;
    private BigDecimal montoTotal;
    private EstadoReserva estado;
    private String observaciones;
    private LocalDateTime creadoEn;

    public Reserva() {
        this.estado = EstadoReserva.PENDIENTE;
    }

    public Reserva(Long id, Long canchaId, Long organizadorId, LocalDate fecha,
                   LocalTime horaInicio, LocalTime horaFin, BigDecimal horasDuracion,
                   int cantidadParticipantes, BigDecimal montoTotal, EstadoReserva estado,
                   String observaciones, LocalDateTime creadoEn) {
        this.id = id;
        this.canchaId = canchaId;
        this.organizadorId = organizadorId;
        this.fecha = fecha;
        this.horaInicio = horaInicio;
        this.horaFin = horaFin;
        this.horasDuracion = horasDuracion;
        this.cantidadParticipantes = cantidadParticipantes;
        this.montoTotal = montoTotal;
        this.estado = estado;
        this.observaciones = observaciones;
        this.creadoEn = creadoEn;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getCanchaId() {
        return canchaId;
    }

    public void setCanchaId(Long canchaId) {
        this.canchaId = canchaId;
    }

    public Long getOrganizadorId() {
        return organizadorId;
    }

    public void setOrganizadorId(Long organizadorId) {
        this.organizadorId = organizadorId;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public void setFecha(LocalDate fecha) {
        this.fecha = fecha;
    }

    public LocalTime getHoraInicio() {
        return horaInicio;
    }

    public void setHoraInicio(LocalTime horaInicio) {
        this.horaInicio = horaInicio;
    }

    public LocalTime getHoraFin() {
        return horaFin;
    }

    public void setHoraFin(LocalTime horaFin) {
        this.horaFin = horaFin;
    }

    public BigDecimal getHorasDuracion() {
        return horasDuracion;
    }

    public void setHorasDuracion(BigDecimal horasDuracion) {
        this.horasDuracion = horasDuracion;
    }

    public int getCantidadParticipantes() {
        return cantidadParticipantes;
    }

    public void setCantidadParticipantes(int cantidadParticipantes) {
        this.cantidadParticipantes = cantidadParticipantes;
    }

    public BigDecimal getMontoTotal() {
        return montoTotal;
    }

    public void setMontoTotal(BigDecimal montoTotal) {
        this.montoTotal = montoTotal;
    }

    public EstadoReserva getEstado() {
        return estado;
    }

    public void setEstado(EstadoReserva estado) {
        this.estado = estado;
    }

    public String getObservaciones() {
        return observaciones;
    }

    public void setObservaciones(String observaciones) {
        this.observaciones = observaciones;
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
        if (!(o instanceof Reserva other)) return false;
        return Objects.equals(id, other.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }

    @Override
    public String toString() {
        return "Reserva{id=%d, canchaId=%d, organizadorId=%d, fecha=%s, horario=%s-%s, montoTotal=%s, estado=%s}"
                .formatted(id, canchaId, organizadorId, fecha, horaInicio, horaFin, montoTotal, estado);
    }
}
