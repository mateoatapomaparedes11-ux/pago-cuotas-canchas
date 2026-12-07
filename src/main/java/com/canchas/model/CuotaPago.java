package com.canchas.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Representa la cuota individual asignada a un participante dentro de una reserva
 * y el detalle de su pago.
 */
public class CuotaPago {

    private Long id;
    private Long reservaId;
    private Long participanteId;
    private BigDecimal montoCuota;
    private EstadoCuota estado;
    private LocalDateTime fechaPago;
    private MedioPago medioPago;
    private String numeroOperacion;
    private LocalDateTime creadoEn;

    public CuotaPago() {
        this.estado = EstadoCuota.PENDIENTE;
    }

    public CuotaPago(Long id, Long reservaId, Long participanteId, BigDecimal montoCuota,
                     EstadoCuota estado, LocalDateTime fechaPago, MedioPago medioPago,
                     String numeroOperacion, LocalDateTime creadoEn) {
        this.id = id;
        this.reservaId = reservaId;
        this.participanteId = participanteId;
        this.montoCuota = montoCuota;
        this.estado = estado;
        this.fechaPago = fechaPago;
        this.medioPago = medioPago;
        this.numeroOperacion = numeroOperacion;
        this.creadoEn = creadoEn;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getReservaId() {
        return reservaId;
    }

    public void setReservaId(Long reservaId) {
        this.reservaId = reservaId;
    }

    public Long getParticipanteId() {
        return participanteId;
    }

    public void setParticipanteId(Long participanteId) {
        this.participanteId = participanteId;
    }

    public BigDecimal getMontoCuota() {
        return montoCuota;
    }

    public void setMontoCuota(BigDecimal montoCuota) {
        this.montoCuota = montoCuota;
    }

    public EstadoCuota getEstado() {
        return estado;
    }

    public void setEstado(EstadoCuota estado) {
        this.estado = estado;
    }

    public LocalDateTime getFechaPago() {
        return fechaPago;
    }

    public void setFechaPago(LocalDateTime fechaPago) {
        this.fechaPago = fechaPago;
    }

    public MedioPago getMedioPago() {
        return medioPago;
    }

    public void setMedioPago(MedioPago medioPago) {
        this.medioPago = medioPago;
    }

    public String getNumeroOperacion() {
        return numeroOperacion;
    }

    public void setNumeroOperacion(String numeroOperacion) {
        this.numeroOperacion = numeroOperacion;
    }

    public LocalDateTime getCreadoEn() {
        return creadoEn;
    }

    public void setCreadoEn(LocalDateTime creadoEn) {
        this.creadoEn = creadoEn;
    }

    public boolean estaPagada() {
        return estado == EstadoCuota.PAGADO;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CuotaPago other)) return false;
        return Objects.equals(id, other.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }

    @Override
    public String toString() {
        return "CuotaPago{id=%d, reservaId=%d, participanteId=%d, montoCuota=%s, estado=%s, medioPago=%s}"
                .formatted(id, reservaId, participanteId, montoCuota, estado, medioPago);
    }
}
