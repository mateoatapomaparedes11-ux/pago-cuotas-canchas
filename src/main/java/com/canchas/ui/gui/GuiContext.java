package com.canchas.ui.gui;

import com.canchas.model.Usuario;

/**
 * Contrato entre la ventana principal y los paneles: acceso a servicios, organizador activo,
 * mensajes de estado y navegación. Evita duplicar lógica de negocio en la vista.
 */
public interface GuiContext {

    GuiServices services();

    Usuario activeOrganizer();

    /** Recarga el selector de organizador; si {@code preferred} no es null queda seleccionado. */
    void refreshOrganizers(Usuario preferred);

    void showSuccess(String mensaje);

    void showError(String mensaje);

    /** Navega a la vista de reservas y selecciona la reserva recién creada. */
    void reservationCreated(long reservaId);
}
