package it.torino.traffico.model;

/**
 * Stato sintetico della circolazione rilevata dal sensore.
 */
public enum TrafficStatus {
    SCORREVOLE("Scorrevole"),
    MODERATO("Moderato"),
    RALLENTATO("Rallentato"),
    NESSUN_DATO("Nessun dato");

    private final String etichetta;

    TrafficStatus(String etichetta) {
        this.etichetta = etichetta;
    }

    public String getEtichetta() {
        return etichetta;
    }

    public static TrafficStatus fromMeasurement(int accuracy, double flow, double speed) {
        if (accuracy <= 0 || (flow <= 0 && speed <= 0)) {
            return NESSUN_DATO;
        }
        if (speed >= 40.0) {
            return SCORREVOLE;
        }
        if (speed >= 20.0) {
            return MODERATO;
        }
        return RALLENTATO;
    }
}
