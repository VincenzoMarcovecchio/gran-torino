package it.torino.traffico.service;

import it.torino.traffico.model.TrafficDashboardResponse;
import it.torino.traffico.model.TrafficSensor;
import it.torino.traffico.model.TrafficStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

/**
 * Servizio per il recupero e la cache dei dati XML 5T Torino.
 */
@Service
public class TrafficService {

    private static final Logger log = LoggerFactory.getLogger(TrafficService.class);

    private final TrafficXmlParser parser;
    private final HttpClient httpClient;
    private final URI apiUri;
    private final Duration timeout;
    private final long cacheTtlSeconds;

    private volatile TrafficDashboardResponse cachedResponse;
    private volatile Instant lastFetchTime;

    public TrafficService(
            TrafficXmlParser parser,
            @Value("${traffic.api.url:https://opendata.5t.torino.it/get_fdt}") String apiUrl,
            @Value("${traffic.api.timeout-seconds:15}") int timeoutSeconds,
            @Value("${traffic.cache.ttl-seconds:120}") long cacheTtlSeconds) {
        this.parser = parser;
        this.apiUri = URI.create(apiUrl);
        this.timeout = Duration.ofSeconds(timeoutSeconds);
        this.cacheTtlSeconds = cacheTtlSeconds;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(this.timeout)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    public TrafficDashboardResponse getTrafficData(boolean forceRefresh, String query, String stato, boolean soloAttivi) {
        TrafficDashboardResponse base = loadOrRefresh(forceRefresh);

        boolean hasFilters = (query != null && !query.isBlank())
                || (stato != null && !stato.isBlank() && !"TUTTI".equalsIgnoreCase(stato))
                || soloAttivi;

        if (!hasFilters) {
            return base;
        }

        String normalizedQuery = query == null ? "" : query.trim().toLowerCase(Locale.ITALIAN);
        List<TrafficSensor> filtered = base.sensors().stream()
                .filter(s -> normalizedQuery.isEmpty()
                        || s.roadName().toLowerCase(Locale.ITALIAN).contains(normalizedQuery)
                        || s.lcd1().contains(normalizedQuery))
                .filter(s -> !soloAttivi || s.status() != TrafficStatus.NESSUN_DATO)
                .filter(s -> stato == null || stato.isBlank() || "TUTTI".equalsIgnoreCase(stato)
                        || s.status().name().equalsIgnoreCase(stato)
                        || s.statusLabel().equalsIgnoreCase(stato))
                .toList();

        return new TrafficDashboardResponse(
                base.source(),
                base.datatype(),
                base.generationTime(),
                base.startTime(),
                base.endTime(),
                base.fetchedAt(),
                base.fromCache(),
                base.warning(),
                base.summary(),
                filtered
        );
    }

    private synchronized TrafficDashboardResponse loadOrRefresh(boolean forceRefresh) {
        Instant now = Instant.now();
        if (!forceRefresh && cachedResponse != null && lastFetchTime != null
                && now.minusSeconds(cacheTtlSeconds).isBefore(lastFetchTime)) {
            return withCacheFlag(cachedResponse, true, null);
        }

        try {
            HttpRequest request = HttpRequest.newBuilder(apiUri)
                    .timeout(timeout)
                    .header("Accept", "application/xml, text/xml;q=0.9, */*;q=0.8")
                    .header("User-Agent", "TorinoTrafficDashboard/1.0")
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException("Risposta HTTP non valida da 5T: " + response.statusCode());
            }

            TrafficDashboardResponse parsed = parser.parse(response.body(), now.toString());
            this.cachedResponse = parsed;
            this.lastFetchTime = now;
            return parsed;
        } catch (Exception e) {
            log.warn("Errore durante il recupero dati da {}: {}", apiUri, e.getMessage());
            if (cachedResponse != null) {
                return withCacheFlag(
                        cachedResponse,
                        true,
                        "Impossibile contattare il server 5T in questo momento; mostrati i dati in cache."
                );
            }
            throw new IllegalStateException("Impossibile recuperare i dati di traffico da 5T: " + e.getMessage(), e);
        }
    }

    private TrafficDashboardResponse withCacheFlag(TrafficDashboardResponse source, boolean fromCache, String warning) {
        return new TrafficDashboardResponse(
                source.source(),
                source.datatype(),
                source.generationTime(),
                source.startTime(),
                source.endTime(),
                source.fetchedAt(),
                fromCache,
                warning,
                source.summary(),
                source.sensors()
        );
    }
}
