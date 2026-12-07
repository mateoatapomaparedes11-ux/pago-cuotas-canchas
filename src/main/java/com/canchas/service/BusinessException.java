package com.canchas.service;

/**
 * Excepción de dominio para comunicar incumplimientos de reglas de negocio o validaciones.
 */
public class BusinessException extends RuntimeException {

    public BusinessException(String message) {
        super(message);
    }

    public BusinessException(String message, Throwable cause) {
        super(message, cause);
    }
}
