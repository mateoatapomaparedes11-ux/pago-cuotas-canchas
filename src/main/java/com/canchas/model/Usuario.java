package com.canchas.model;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Representa un usuario del sistema, quien puede actuar como organizador o participante.
 */
public class Usuario {

    private Long id;
    private String nombreCompleto;
    private String email;
    private String telefono;
    private String documento;
    private boolean activo;
    private LocalDateTime creadoEn;

    public Usuario() {
        this.activo = true;
    }

    public Usuario(Long id, String nombreCompleto, String email, String telefono,
                   String documento, boolean activo, LocalDateTime creadoEn) {
        this.id = id;
        this.nombreCompleto = nombreCompleto;
        this.email = email;
        this.telefono = telefono;
        this.documento = documento;
        this.activo = activo;
        this.creadoEn = creadoEn;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNombreCompleto() {
        return nombreCompleto;
    }

    public void setNombreCompleto(String nombreCompleto) {
        this.nombreCompleto = nombreCompleto;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getTelefono() {
        return telefono;
    }

    public void setTelefono(String telefono) {
        this.telefono = telefono;
    }

    public String getDocumento() {
        return documento;
    }

    public void setDocumento(String documento) {
        this.documento = documento;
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

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Usuario other)) return false;
        return Objects.equals(id, other.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }

    @Override
    public String toString() {
        return "Usuario{id=%d, nombreCompleto='%s', email='%s', documento='%s', activo=%s}"
                .formatted(id, nombreCompleto, email, documento, activo);
    }
}
