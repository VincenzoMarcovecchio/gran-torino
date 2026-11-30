package it.torino.traffico.controller;

import it.torino.traffico.model.TrafficDashboardResponse;
import it.torino.traffico.service.TrafficService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

/**
 * Controller REST per la dashboard del traffico di Torino.
 */
@RestController
@RequestMapping("/api")
public class TrafficController {

    private final TrafficService trafficService;

    public TrafficController(TrafficService trafficService) {
        this.trafficService = trafficService;
    }

    @GetMapping("/traffico")
    public ResponseEntity<?> getTraffico(
            @RequestParam(name = "q", required = false) String query,
            @RequestParam(name = "stato", required = false) String stato,
            @RequestParam(name = "soloAttivi", defaultValue = "false") boolean soloAttivi) {
        try {
            TrafficDashboardResponse data = trafficService.getTrafficData(false, query, stato, soloAttivi);
            return ResponseEntity.ok(data);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of(
                    "errore", "Servizio 5T temporaneamente non disponibile",
                    "dettaglio", e.getMessage(),
                    "timestamp", Instant.now().toString()
            ));
        }
    }

    @PostMapping("/traffico/aggiorna")
    public ResponseEntity<?> aggiornaTraffico() {
        try {
            TrafficDashboardResponse data = trafficService.getTrafficData(true, null, null, false);
            return ResponseEntity.ok(data);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of(
                    "errore", "Aggiornamento da 5T non riuscito",
                    "dettaglio", e.getMessage(),
                    "timestamp", Instant.now().toString()
            ));
        }
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of(
                "status", "UP",
                "servizio", "torino-traffico-dashboard",
                "timestamp", Instant.now().toString()
        );
    }
}
