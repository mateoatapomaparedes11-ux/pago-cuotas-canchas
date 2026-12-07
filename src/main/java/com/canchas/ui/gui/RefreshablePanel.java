package com.canchas.ui.gui;

/**
 * Paneles que recargan sus datos desde PostgreSQL cada vez que se muestran.
 */
interface RefreshablePanel {

    void onShown();
}
