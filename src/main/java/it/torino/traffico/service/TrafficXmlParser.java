package it.torino.traffico.service;

import it.torino.traffico.model.TrafficDashboardResponse;
import it.torino.traffico.model.TrafficSensor;
import it.torino.traffico.model.TrafficStatus;
import it.torino.traffico.model.TrafficSummary;
import org.springframework.stereotype.Component;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Parser XML per il feed 5T Torino (SIMONE traffic_data / FDT_data).
 */
@Component
public class TrafficXmlParser {

    public TrafficDashboardResponse parse(String xmlContent, String fetchedAt) {
        if (xmlContent == null || xmlContent.isBlank()) {
            throw new IllegalArgumentException("Il contenuto XML ricevuto è vuoto.");
        }

        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setNamespaceAware(true);

            DocumentBuilder builder = factory.newDocumentBuilder();
            Document doc = builder.parse(new ByteArrayInputStream(xmlContent.getBytes(StandardCharsets.UTF_8)));
            Element root = doc.getDocumentElement();

            String source = attr(root, "source", "5T");
            String datatype = attr(root, "datatype", "misura");
            String generationTime = attr(root, "generation_time", "");
            String startTime = attr(root, "start_time", "");
            String endTime = attr(root, "end_time", "");

            NodeList nodes = root.getElementsByTagNameNS("*", "FDT_data");
            if (nodes.getLength() == 0) {
                nodes = root.getElementsByTagName("FDT_data");
            }

            List<TrafficSensor> sensors = new ArrayList<>(nodes.getLength());
            for (int i = 0; i < nodes.getLength(); i++) {
                Element el = (Element) nodes.item(i);
                sensors.add(parseSensor(el));
            }

            TrafficSummary summary = buildSummary(sensors);
            return new TrafficDashboardResponse(
                    source,
                    datatype,
                    generationTime,
                    startTime,
                    endTime,
                    fetchedAt != null ? fetchedAt : Instant.now().toString(),
                    false,
                    null,
                    summary,
                    sensors
            );
        } catch (Exception e) {
            throw new IllegalStateException("Errore durante il parsing dell'XML 5T: " + e.getMessage(), e);
        }
    }

    private TrafficSensor parseSensor(Element el) {
        String lcd1 = attr(el, "lcd1", "");
        String roadLcd = attr(el, "Road_LCD", "");
        String roadName = attr(el, "Road_name", "Strada sconosciuta").trim();
        int offset = parseInt(attr(el, "offset", "0"), 0);
        String direction = attr(el, "direction", "positive");
        String directionLabel = "negative".equalsIgnoreCase(direction) ? "Negativa (ritorno)" : "Positiva (andata)";
        double lat = parseDouble(attr(el, "lat", "0"), 0.0);
        double lng = parseDouble(attr(el, "lng", "0"), 0.0);
        int accuracy = parseInt(attr(el, "accuracy", "0"), 0);
        int period = parseInt(attr(el, "period", "5"), 5);

        double flow = 0.0;
        double speed = 0.0;
        NodeList speedFlows = el.getElementsByTagNameNS("*", "speedflow");
        if (speedFlows.getLength() == 0) {
            speedFlows = el.getElementsByTagName("speedflow");
        }
        if (speedFlows.getLength() > 0) {
            Element sf = (Element) speedFlows.item(0);
            flow = parseDouble(attr(sf, "flow", "0"), 0.0);
            speed = parseDouble(attr(sf, "speed", "0"), 0.0);
        }

        TrafficStatus status = TrafficStatus.fromMeasurement(accuracy, flow, speed);
        return new TrafficSensor(
                lcd1,
                roadLcd,
                roadName,
                offset,
                direction,
                directionLabel,
                lat,
                lng,
                accuracy,
                period,
                flow,
                speed,
                status,
                status.getEtichetta()
        );
    }

    public TrafficSummary buildSummary(List<TrafficSensor> sensors) {
        int total = sensors.size();
        int active = 0;
        double sumFlow = 0.0;
        double sumSpeed = 0.0;
        int speedSamples = 0;
        double maxFlow = 0.0;

        Map<String, Integer> statusCounts = new LinkedHashMap<>();
        for (TrafficStatus st : TrafficStatus.values()) {
            statusCounts.put(st.getEtichetta(), 0);
        }

        for (TrafficSensor s : sensors) {
            statusCounts.merge(s.status().getEtichetta(), 1, Integer::sum);
            if (s.status() != TrafficStatus.NESSUN_DATO) {
                active++;
                sumFlow += s.flow();
                if (s.flow() > maxFlow) {
                    maxFlow = s.flow();
                }
                if (s.speed() > 0) {
                    sumSpeed += s.speed();
                    speedSamples++;
                }
            }
        }

        double avgFlow = active > 0 ? round1(sumFlow / active) : 0.0;
        double avgSpeed = speedSamples > 0 ? round1(sumSpeed / speedSamples) : 0.0;

        List<TrafficSensor> topFlow = sensors.stream()
                .filter(s -> s.status() != TrafficStatus.NESSUN_DATO && s.flow() > 0)
                .sorted(Comparator.comparingDouble(TrafficSensor::flow).reversed())
                .limit(10)
                .toList();

        List<TrafficSensor> slowest = sensors.stream()
                .filter(s -> s.status() != TrafficStatus.NESSUN_DATO && s.speed() > 0)
                .sorted(Comparator.comparingDouble(TrafficSensor::speed))
                .limit(10)
                .toList();

        return new TrafficSummary(
                total,
                active,
                total - active,
                avgFlow,
                avgSpeed,
                round1(maxFlow),
                statusCounts,
                topFlow,
                slowest
        );
    }

    private static String attr(Element el, String name, String fallback) {
        String val = el.getAttribute(name);
        return (val == null || val.isBlank()) ? fallback : val;
    }

    private static int parseInt(String val, int fallback) {
        try {
            return Integer.parseInt(val.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static double parseDouble(String val, double fallback) {
        try {
            return Double.parseDouble(val.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
