const STATUS_COLORS = {
    SCORREVOLE: '#16a34a',
    MODERATO: '#f59e0b',
    RALLENTATO: '#dc2626',
    NESSUN_DATO: '#94a3b8'
};

const REFRESH_INTERVAL_SEC = 300;
let secondsLeft = REFRESH_INTERVAL_SEC;
let allSensors = [];
let sortKey = 'flow';
let sortAsc = false;

let map;
let markersLayer;
const markersById = new Map();
let statusChart;
let topFlowChart;

document.addEventListener('DOMContentLoaded', () => {
    initMap();
    bindEvents();
    loadData(false);
    setInterval(tickCountdown, 1000);
});

function initMap() {
    map = L.map('mappa').setView([45.0703, 7.6869], 12);
    L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
        maxZoom: 18,
        attribution: '&copy; OpenStreetMap'
    }).addTo(map);
    markersLayer = L.layerGroup().addTo(map);
}

function bindEvents() {
    document.getElementById('btn-aggiorna').addEventListener('click', () => loadData(true));
    document.getElementById('filtro-testo').addEventListener('input', applyFiltersAndRender);
    document.getElementById('filtro-stato').addEventListener('change', applyFiltersAndRender);
    document.getElementById('filtro-attivi').addEventListener('change', applyFiltersAndRender);

    document.querySelectorAll('th.sortable').forEach(th => {
        th.addEventListener('click', () => {
            const key = th.dataset.sort;
            if (sortKey === key) {
                sortAsc = !sortAsc;
            } else {
                sortKey = key;
                sortAsc = key === 'roadName' || key === 'directionLabel' || key === 'statusLabel';
            }
            applyFiltersAndRender();
        });
    });
}

function tickCountdown() {
    secondsLeft -= 1;
    if (secondsLeft <= 0) {
        secondsLeft = REFRESH_INTERVAL_SEC;
        loadData(true);
    }
    const mins = String(Math.floor(secondsLeft / 60)).padStart(2, '0');
    const secs = String(secondsLeft % 60).padStart(2, '0');
    document.getElementById('countdown-pill').textContent = `Prossimo agg.: ${mins}:${secs}`;
}

async function loadData(forceRefresh) {
    const btn = document.getElementById('btn-aggiorna');
    btn.disabled = true;
    btn.textContent = 'Aggiornamento...';

    try {
        const endpoint = forceRefresh ? '/api/traffico/aggiorna' : '/api/traffico';
        const response = await fetch(endpoint, { method: forceRefresh ? 'POST' : 'GET' });
        const payload = await response.json();

        if (!response.ok) {
            throw new Error(payload.dettaglio || payload.errore || 'Errore sconosciuto');
        }

        allSensors = payload.sensors || [];
        renderHeaderMeta(payload);
        renderWarning(payload.warning, false);
        renderKpis(payload.summary);
        renderCharts(payload.summary);
        applyFiltersAndRender();
        secondsLeft = REFRESH_INTERVAL_SEC;
    } catch (err) {
        renderWarning(`Impossibile caricare i dati: ${err.message}`, true);
    } finally {
        btn.disabled = false;
        btn.textContent = 'Aggiorna ora';
    }
}

function renderHeaderMeta(payload) {
    const start = formatOraItaliana(payload.startTime);
    const end = formatOraItaliana(payload.endTime);
    const pill = document.getElementById('finestra-temporale');
    if (start && end) {
        pill.textContent = `Rilevazione: ${start} – ${end}`;
    } else if (payload.fetchedAt) {
        pill.textContent = `Aggiornato: ${formatOraItaliana(payload.fetchedAt)}`;
    }
}

function formatOraItaliana(iso) {
    if (!iso) return '';
    const date = new Date(iso);
    if (Number.isNaN(date.getTime())) return iso;
    return date.toLocaleTimeString('it-IT', {
        timeZone: 'Europe/Rome',
        hour: '2-digit',
        minute: '2-digit'
    });
}

function renderWarning(message, isError) {
    const banner = document.getElementById('avviso-banner');
    if (!message) {
        banner.classList.add('hidden');
        banner.textContent = '';
        return;
    }
    banner.textContent = message;
    banner.classList.remove('hidden');
    banner.classList.toggle('error', Boolean(isError));
}

function renderKpis(summary) {
    if (!summary) return;
    document.getElementById('kpi-attivi').textContent = summary.activeSensors.toLocaleString('it-IT');
    document.getElementById('kpi-totali').textContent = `su ${summary.totalSensors.toLocaleString('it-IT')} postazioni totali`;
    document.getElementById('kpi-flusso').textContent = `${summary.averageFlow.toLocaleString('it-IT')} veic/h`;
    document.getElementById('kpi-flusso-max').textContent = `Picco massimo: ${summary.maxFlow.toLocaleString('it-IT')} veic/h`;
    document.getElementById('kpi-velocita').textContent = `${summary.averageSpeed.toLocaleString('it-IT')} km/h`;

    const rallentati = summary.statusCounts['Rallentato'] || 0;
    const moderati = summary.statusCounts['Moderato'] || 0;
    document.getElementById('kpi-rallentati').textContent = rallentati.toLocaleString('it-IT');
    document.getElementById('kpi-moderati').textContent = `Traffico moderato: ${moderati.toLocaleString('it-IT')}`;
}

function renderCharts(summary) {
    if (!summary) return;

    const labels = ['Scorrevole', 'Moderato', 'Rallentato', 'Nessun dato'];
    const values = labels.map(l => summary.statusCounts[l] || 0);
    const colors = [
        STATUS_COLORS.SCORREVOLE,
        STATUS_COLORS.MODERATO,
        STATUS_COLORS.RALLENTATO,
        STATUS_COLORS.NESSUN_DATO
    ];

    if (statusChart) statusChart.destroy();
    statusChart = new Chart(document.getElementById('chart-stati'), {
        type: 'doughnut',
        data: {
            labels,
            datasets: [{ data: values, backgroundColor: colors, borderWidth: 1 }]
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            plugins: {
                legend: { position: 'right' }
            }
        }
    });

    const topRoads = summary.topFlowRoads || [];
    const barLabels = topRoads.map(r => shortenRoad(r.roadName));
    const barValues = topRoads.map(r => r.flow);

    if (topFlowChart) topFlowChart.destroy();
    topFlowChart = new Chart(document.getElementById('chart-top-flusso'), {
        type: 'bar',
        data: {
            labels: barLabels,
            datasets: [{
                label: 'Flusso (veic/h)',
                data: barValues,
                backgroundColor: '#2563eb',
                borderRadius: 4
            }]
        },
        options: {
            indexAxis: 'y',
            responsive: true,
            maintainAspectRatio: false,
            plugins: {
                legend: { display: false }
            },
            scales: {
                x: { beginAtZero: true }
            }
        }
    });
}

function shortenRoad(name) {
    if (!name) return '';
    return name.length > 26 ? `${name.slice(0, 24)}…` : name;
}

function applyFiltersAndRender() {
    const query = document.getElementById('filtro-testo').value.trim().toLowerCase();
    const stato = document.getElementById('filtro-stato').value;
    const soloAttivi = document.getElementById('filtro-attivi').checked;

    const filtered = allSensors.filter(s => {
        if (soloAttivi && s.status === 'NESSUN_DATO') return false;
        if (stato !== 'TUTTI' && s.status !== stato) return false;
        if (query) {
            const matchName = s.roadName.toLowerCase().includes(query);
            const matchLcd = s.lcd1.toLowerCase().includes(query);
            if (!matchName && !matchLcd) return false;
        }
        return true;
    });

    filtered.sort((a, b) => {
        const va = a[sortKey];
        const vb = b[sortKey];
        if (typeof va === 'number' && typeof vb === 'number') {
            return sortAsc ? va - vb : vb - va;
        }
        return sortAsc
            ? String(va).localeCompare(String(vb), 'it')
            : String(vb).localeCompare(String(va), 'it');
    });

    renderMap(filtered);
    renderTable(filtered);
}

function renderMap(sensors) {
    markersLayer.clearLayers();
    markersById.clear();

    sensors.forEach(s => {
        if (!s.lat || !s.lng) return;
        const color = STATUS_COLORS[s.status] || STATUS_COLORS.NESSUN_DATO;
        const marker = L.circleMarker([s.lat, s.lng], {
            radius: s.status === 'NESSUN_DATO' ? 5 : 7,
            color: '#ffffff',
            weight: 1.5,
            fillColor: color,
            fillOpacity: s.status === 'NESSUN_DATO' ? 0.55 : 0.9
        });

        marker.bindPopup(`
            <strong>${escapeHtml(s.roadName)}</strong><br>
            <span>Stato: <b>${escapeHtml(s.statusLabel)}</b></span><br>
            <span>Direzione: ${escapeHtml(s.directionLabel)}</span><br>
            <span>Flusso: <b>${s.flow.toLocaleString('it-IT')} veic/h</b></span><br>
            <span>Velocità: <b>${s.speed.toLocaleString('it-IT')} km/h</b></span><br>
            <span>Accuratezza: ${s.accuracy}% · LCD ${escapeHtml(s.lcd1)}</span>
        `);

        marker.addTo(markersLayer);
        markersById.set(`${s.lcd1}-${s.direction}-${s.offset}`, marker);
    });
}

function renderTable(sensors) {
    const tbody = document.getElementById('tabella-corpo');
    document.getElementById('conteggio-righe').textContent =
        `${sensors.length.toLocaleString('it-IT')} postazioni visualizzate — clicca una riga per centrare la mappa`;

    if (sensors.length === 0) {
        tbody.innerHTML = '<tr><td colspan="7" class="empty-cell">Nessuna postazione corrisponde ai filtri selezionati.</td></tr>';
        return;
    }

    const fragment = document.createDocumentFragment();
    sensors.forEach(s => {
        const tr = document.createElement('tr');
        tr.innerHTML = `
            <td><strong>${escapeHtml(s.roadName)}</strong></td>
            <td>${escapeHtml(s.directionLabel)}</td>
            <td><span class="badge badge-${s.status}">${escapeHtml(s.statusLabel)}</span></td>
            <td class="num">${s.flow.toLocaleString('it-IT')}</td>
            <td class="num">${s.speed.toLocaleString('it-IT')}</td>
            <td class="num">${s.accuracy}%</td>
            <td><code>${escapeHtml(s.lcd1)}</code></td>
        `;
        tr.addEventListener('click', () => {
            const marker = markersById.get(`${s.lcd1}-${s.direction}-${s.offset}`);
            if (marker && s.lat && s.lng) {
                map.setView([s.lat, s.lng], 15, { animate: true });
                marker.openPopup();
                document.getElementById('mappa').scrollIntoView({ behavior: 'smooth', block: 'center' });
            }
        });
        fragment.appendChild(tr);
    });

    tbody.innerHTML = '';
    tbody.appendChild(fragment);
}

function escapeHtml(text) {
    if (text == null) return '';
    return String(text)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;');
}
