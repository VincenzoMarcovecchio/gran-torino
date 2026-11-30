package it.torino.traffico.model;

/**
 * Singola rilevazione FDT (Flussi di Traffico) per una sezione stradale.
 */
public record TrafficSensor(
        String lcd1,
        String roadLcd,
        String roadName,
        int offset,
        String direction,
        String directionLabel,
        double lat,
        double lng,
        int accuracy,
        int period,
        double flow,
        double speed,
        TrafficStatus status,
        String statusLabel
) {
}
