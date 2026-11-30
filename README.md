# Monitoraggio Traffico Torino — 5T Open Data (JSP)

Dashboard web in **Java (Spring Boot 3 + JSP/JSTL + Java 21)** completamente in **italiano** per visualizzare in tempo reale i flussi di traffico dell'area di Torino forniti dall'API XML ufficiale di **5T S.r.l.**:
[`https://opendata.5t.torino.it/get_fdt`](https://opendata.5t.torino.it/get_fdt).

## Funzionalità principali

- **Vista JSP + JSTL**: la pagina principale (`dashboard.jsp`) viene renderizzata lato server tramite `DashboardController`, con rendering iniziale di KPI, avvisi e tabella delle rilevazioni.
- **Parsing XML sicuro**: legge in tempo reale il feed SIMONE (`traffic_data` / `FDT_data` con `<speedflow flow="..." speed="..."/>`) e gestisce la cache in memoria (TTL configurabile, predefinito 120s) con fallback automatico in caso di errori temporanei.
- **Mappa interattiva (Leaflet)** e **Grafici (Chart.js)**: aggiornamento dinamico tramite l'endpoint JSON `/api/traffico`, marker colorati per stato (*Scorrevole*, *Moderato*, *Rallentato*, *Nessun dato*) e auto-aggiornamento ogni 5 minuti.
- **Tabella filtrabile e ordinabile**: ricerca per nome strada o codice LCD, filtro per stato, opzione *Solo sensori attivi* e centramento automatico della mappa al clic.

## Endpoint principali

- `GET /` — vista **JSP** (`src/main/webapp/WEB-INF/jsp/dashboard.jsp`).
- `GET /api/traffico` — dati JSON per mappa, grafici e aggiornamenti live (parametri opzionali `q`, `stato`, `soloAttivi`).
- `POST /api/traffico/aggiorna` — forza il ricaricamento dall'API 5T.
- `GET /api/health` — endpoint di health check per Render.

## Esecuzione in locale

Con Maven e Java 21 installati (il progetto produce un `.war` eseguibile per supportare JSP su Tomcat embedded):

```bash
mvn spring-boot:run
```

Oppure tramite Docker:

```bash
docker build -t torino-traffico-jsp .
docker run -p 8080:8080 torino-traffico-jsp
```

Apri quindi [http://localhost:8080](http://localhost:8080).

## Deploy su Render

Il repository include già `Dockerfile` e `render.yaml` configurati per **Render**:

1. Carica il progetto su GitHub / GitLab.
2. Su Render scegli **New + → Blueprint** (oppure **Web Service** con runtime **Docker**) e collega il repository.
3. Render rileverà automaticamente `render.yaml`, compilerà il `.war` con Java 21 + Maven, userà la variabile d'ambiente `PORT` e verificherà lo stato su `/api/health`.
