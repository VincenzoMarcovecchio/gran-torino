<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<!DOCTYPE html>
<html lang="it">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Monitoraggio Traffico Torino — 5T Open Data (JSP)</title>
    <link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css"
          integrity="sha256-p4NxAoJBhIIN+hmNHrzRCf9tD/miZyoHS5obTRR9BMY=" crossorigin=""/>
    <link rel="stylesheet" href="<c:url value='/styles.css'/>">
</head>
<body>
<header class="topbar">
    <div class="container topbar-inner">
        <div class="brand">
            <div class="brand-badge" aria-hidden="true">5T</div>
            <div>
                <h1>Monitoraggio Traffico Torino</h1>
                <p class="subtitle">Flussi di traffico in tempo reale — Open Data 5T (<code>get_fdt</code>)</p>
            </div>
        </div>
        <div class="topbar-actions">
            <div class="meta-pill" id="finestra-temporale">
                <c:choose>
                    <c:when test="${not empty dati and not empty dati.startTime()}">
                        Finestra UTC: <c:out value="${dati.startTime()}"/>
                    </c:when>
                    <c:otherwise>Finestra: in attesa...</c:otherwise>
                </c:choose>
            </div>
            <div class="meta-pill" id="countdown-pill">Prossimo agg.: 05:00</div>
            <button id="btn-aggiorna" class="btn-primary" type="button">Aggiorna ora</button>
        </div>
    </div>
</header>

<main class="container">
    <c:choose>
        <c:when test="${not empty erroreCaricamento}">
            <div id="avviso-banner" class="alert-banner error" role="alert">
                <c:out value="${erroreCaricamento}"/>
            </div>
        </c:when>
        <c:when test="${not empty dati and not empty dati.warning()}">
            <div id="avviso-banner" class="alert-banner" role="alert">
                <c:out value="${dati.warning()}"/>
            </div>
        </c:when>
        <c:otherwise>
            <div id="avviso-banner" class="alert-banner hidden" role="alert"></div>
        </c:otherwise>
    </c:choose>

    <section class="kpi-grid" aria-label="Indicatori principali">
        <article class="kpi-card">
            <span class="kpi-label">Sensori attivi</span>
            <strong class="kpi-value" id="kpi-attivi">
                <c:out value="${riepilogo != null ? riepilogo.activeSensors() : '—'}"/>
            </strong>
            <span class="kpi-sub" id="kpi-totali">
                su <c:out value="${riepilogo != null ? riepilogo.totalSensors() : '—'}"/> postazioni totali
            </span>
        </article>
        <article class="kpi-card">
            <span class="kpi-label">Flusso medio</span>
            <strong class="kpi-value" id="kpi-flusso">
                <c:choose>
                    <c:when test="${riepilogo != null}"><c:out value="${riepilogo.averageFlow()}"/> veic/h</c:when>
                    <c:otherwise>—</c:otherwise>
                </c:choose>
            </strong>
            <span class="kpi-sub" id="kpi-flusso-max">
                Picco massimo: <c:out value="${riepilogo != null ? riepilogo.maxFlow() : '—'}"/> veic/h
            </span>
        </article>
        <article class="kpi-card">
            <span class="kpi-label">Velocità media</span>
            <strong class="kpi-value" id="kpi-velocita">
                <c:choose>
                    <c:when test="${riepilogo != null}"><c:out value="${riepilogo.averageSpeed()}"/> km/h</c:when>
                    <c:otherwise>—</c:otherwise>
                </c:choose>
            </strong>
            <span class="kpi-sub">Media sui sensori attivi</span>
        </article>
        <article class="kpi-card">
            <span class="kpi-label">Tratti rallentati</span>
            <strong class="kpi-value" id="kpi-rallentati">
                <c:out value="${riepilogo != null ? riepilogo.statusCounts()['Rallentato'] : '—'}"/>
            </strong>
            <span class="kpi-sub" id="kpi-moderati">
                Traffico moderato: <c:out value="${riepilogo != null ? riepilogo.statusCounts()['Moderato'] : '—'}"/>
            </span>
        </article>
    </section>

    <section class="visual-grid">
        <article class="panel map-panel">
            <div class="panel-header">
                <h2>Mappa sensori su Torino e cintura</h2>
                <div class="legend">
                    <span><i class="dot scorrevole"></i>Scorrevole (&ge;40 km/h)</span>
                    <span><i class="dot moderato"></i>Moderato (20–39 km/h)</span>
                    <span><i class="dot rallentato"></i>Rallentato (&lt;20 km/h)</span>
                    <span><i class="dot nessun-dato"></i>Nessun dato</span>
                </div>
            </div>
            <div id="mappa" class="map-box"></div>
        </article>

        <div class="charts-stack">
            <article class="panel chart-panel">
                <div class="panel-header">
                    <h2>Distribuzione stato del traffico</h2>
                </div>
                <div class="chart-wrap">
                    <canvas id="chart-stati"></canvas>
                </div>
            </article>
            <article class="panel chart-panel">
                <div class="panel-header">
                    <h2>Top 10 strade per flusso (veic/h)</h2>
                </div>
                <div class="chart-wrap">
                    <canvas id="chart-top-flusso"></canvas>
                </div>
            </article>
        </div>
    </section>

    <section class="panel table-panel">
        <div class="panel-header table-header">
            <div>
                <h2>Elenco rilevazioni stradali</h2>
                <p class="table-hint" id="conteggio-righe">
                    <c:out value="${sensori.size()}"/> postazioni visualizzate — clicca una riga per centrare la mappa
                </p>
            </div>
            <form class="filters" method="get" action="<c:url value='/'/>">
                <input id="filtro-testo" name="q" type="search"
                       value="<c:out value='${filtroTesto}'/>"
                       placeholder="Cerca strada o codice LCD..." aria-label="Cerca strada">
                <select id="filtro-stato" name="stato" aria-label="Filtra per stato">
                    <option value="TUTTI" ${filtroStato == 'TUTTI' ? 'selected' : ''}>Tutti gli stati</option>
                    <option value="SCORREVOLE" ${filtroStato == 'SCORREVOLE' ? 'selected' : ''}>Scorrevole</option>
                    <option value="MODERATO" ${filtroStato == 'MODERATO' ? 'selected' : ''}>Moderato</option>
                    <option value="RALLENTATO" ${filtroStato == 'RALLENTATO' ? 'selected' : ''}>Rallentato</option>
                    <option value="NESSUN_DATO" ${filtroStato == 'NESSUN_DATO' ? 'selected' : ''}>Nessun dato</option>
                </select>
                <label class="checkbox-label">
                    <input id="filtro-attivi" name="soloAttivi" type="checkbox" value="true" ${filtroSoloAttivi ? 'checked' : ''}>
                    <span>Solo sensori attivi</span>
                </label>
            </form>
        </div>

        <div class="table-responsive">
            <table>
                <thead>
                <tr>
                    <th data-sort="roadName" class="sortable">Strada ⇅</th>
                    <th data-sort="directionLabel" class="sortable">Direzione ⇅</th>
                    <th data-sort="statusLabel" class="sortable">Stato ⇅</th>
                    <th data-sort="flow" class="sortable num">Flusso (veic/h) ⇅</th>
                    <th data-sort="speed" class="sortable num">Velocità (km/h) ⇅</th>
                    <th data-sort="accuracy" class="sortable num">Accuratezza ⇅</th>
                    <th>Codice LCD</th>
                </tr>
                </thead>
                <tbody id="tabella-corpo">
                <c:choose>
                    <c:when test="${empty sensori}">
                        <tr>
                            <td colspan="7" class="empty-cell">Nessuna postazione disponibile.</td>
                        </tr>
                    </c:when>
                    <c:otherwise>
                        <c:forEach items="${sensori}" var="s">
                            <tr>
                                <td><strong><c:out value="${s.roadName()}"/></strong></td>
                                <td><c:out value="${s.directionLabel()}"/></td>
                                <td><span class="badge badge-${s.status()}"><c:out value="${s.statusLabel()}"/></span></td>
                                <td class="num"><fmt:formatNumber value="${s.flow()}" maxFractionDigits="1"/></td>
                                <td class="num"><fmt:formatNumber value="${s.speed()}" maxFractionDigits="2"/></td>
                                <td class="num"><c:out value="${s.accuracy()}"/>%</td>
                                <td><code><c:out value="${s.lcd1()}"/></code></td>
                            </tr>
                        </c:forEach>
                    </c:otherwise>
                </c:choose>
                </tbody>
            </table>
        </div>
    </section>
</main>

<footer class="footer">
    <div class="container">
        <span>Fonte dati: <a href="https://opendata.5t.torino.it/get_fdt" target="_blank" rel="noopener">5T S.r.l. Open Data Torino</a> — Aggiornamento feed ogni 5 minuti</span>
    </div>
</footer>

<script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"
        integrity="sha256-20nQCchB9co0qIjJZRGuk2/Z9VM+kNiyxNV1lvTlZBo=" crossorigin=""></script>
<script src="https://cdn.jsdelivr.net/npm/chart.js@4.4.7/dist/chart.umd.min.js"></script>
<script src="<c:url value='/app.js'/>"></script>
</body>
</html>
