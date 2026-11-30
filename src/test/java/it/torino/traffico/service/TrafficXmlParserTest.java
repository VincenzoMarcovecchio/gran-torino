package it.torino.traffico.service;

import it.torino.traffico.model.TrafficDashboardResponse;
import it.torino.traffico.model.TrafficSensor;
import it.torino.traffico.model.TrafficStatus;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TrafficXmlParserTest {

    private final TrafficXmlParser parser = new TrafficXmlParser();

    @Test
    void parsesReal5tXmlAndComputesSummary() {
        String xml = """
                <?xml version="1.0" encoding="utf-8" ?>
                <traffic_data xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                              xmlns="https://simone.5t.torino.it/ns/traffic_data.xsd"
                              datatype="misura"
                              source="5T"
                              generation_time="2026-11-30T09:26:35.091Z"
                              start_time="2026-11-30T09:20:00.000Z"
                              end_time="2026-11-30T09:25:00.000Z">
                    <location_reference><WGS84_info/></location_reference>
                    <FDT_data lcd1="40121" Road_LCD="40118" Road_name="Corso Regina Margherita(TO)" offset="239" direction="positive" lat="45.096231" lng="7.625643" accuracy="0" period="5">
                        <speedflow flow="0" speed="0"/>
                    </FDT_data>
                    <FDT_data lcd1="40189" Road_LCD="40188" Road_name="Corso Unita' D'italia(TO)" offset="160" direction="positive" lat="45.01876" lng="7.66932" accuracy="95" period="5">
                        <speedflow flow="2532" speed="44.21"/>
                    </FDT_data>
                    <FDT_data lcd1="40182" Road_LCD="40180" Road_name="Corso Unione Sovietica(TO)" offset="1261" direction="negative" lat="45.022222" lng="7.634876" accuracy="95" period="5">
                        <speedflow flow="624" speed="17.01"/>
                    </FDT_data>
                </traffic_data>
                """;

        TrafficDashboardResponse response = parser.parse(xml, "2026-11-30T09:27:00Z");

        assertThat(response.source()).isEqualTo("5T");
        assertThat(response.sensors()).hasSize(3);
        assertThat(response.summary().totalSensors()).isEqualTo(3);
        assertThat(response.summary().activeSensors()).isEqualTo(2);
        assertThat(response.summary().inactiveSensors()).isEqualTo(1);
        assertThat(response.summary().maxFlow()).isEqualTo(2532.0);
        assertThat(response.summary().averageFlow()).isEqualTo(1578.0);
        assertThat(response.summary().averageSpeed()).isEqualTo(30.6);

        TrafficSensor inactive = response.sensors().get(0);
        assertThat(inactive.status()).isEqualTo(TrafficStatus.NESSUN_DATO);

        TrafficSensor smooth = response.sensors().get(1);
        assertThat(smooth.status()).isEqualTo(TrafficStatus.SCORREVOLE);

        TrafficSensor slow = response.sensors().get(2);
        assertThat(slow.status()).isEqualTo(TrafficStatus.RALLENTATO);
        assertThat(slow.directionLabel()).isEqualTo("Negativa (ritorno)");
    }
}
