package it.torino.traffico.model;

import java.util.List;

/**
 * Risposta completa restituita alla dashboard.
 */
public record TrafficDashboardResponse(
        String source,
        String datatype,
        String generationTime,
        String startTime,
        String endTime,
        String fetchedAt,
        boolean fromCache,
        String warning,
        TrafficSummary summary,
        List<TrafficSensor> sensors
) {
}
