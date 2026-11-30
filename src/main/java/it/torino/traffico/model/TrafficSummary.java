package it.torino.traffico.model;

import java.util.List;
import java.util.Map;

/**
 * Riepilogo aggregato dei dati di traffico su Torino e area metropolitana.
 */
public record TrafficSummary(
        int totalSensors,
        int activeSensors,
        int inactiveSensors,
        double averageFlow,
        double averageSpeed,
        double maxFlow,
        Map<String, Integer> statusCounts,
        List<TrafficSensor> topFlowRoads,
        List<TrafficSensor> slowestRoads
) {
}
