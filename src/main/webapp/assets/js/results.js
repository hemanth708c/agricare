/**
 * AgriCare Results Page Renderer
 * Loads scan details from GET /api/history/{id} or sessionStorage fallback.
 */
(function () {
    let currentData = null;

    document.addEventListener('DOMContentLoaded', async () => {
        const params = new URLSearchParams(window.location.search);
        const scanId = params.get('scanId');
        const emptyEl = document.getElementById('results-empty');
        const contentEl = document.getElementById('results-content');
        const alertEl = document.getElementById('results-alert');

        let data = null;

        if (scanId) {
            try {
                const res = await fetch(`api/history/${encodeURIComponent(scanId)}`, { credentials: 'same-origin' });
                const json = await res.json();
                if (res.ok && json.success && json.data) {
                    data = normalizeFromHistory(json.data);
                }
            } catch (_) {}
        }

        if (!data) {
            const cached = sessionStorage.getItem('agricare_last_result');
            if (cached) {
                try {
                    const parsed = JSON.parse(cached);
                    if (!scanId || String(parsed.scanId) === String(scanId)) {
                        data = parsed;
                    }
                } catch (_) {}
            }
        }

        if (!data) {
            emptyEl.style.display = 'block';
            return;
        }

        currentData = data;
        renderResult(data, alertEl);
        contentEl.style.display = 'block';
        window.AgriCare.refreshIcons();

        window.addEventListener('agricare:langchange', () => {
            if (currentData) {
                renderResult(currentData, alertEl);
                window.AgriCare.refreshIcons();
            }
        });
    });

    function normalizeFromHistory(h) {
        let topPredictions = [];
        if (h.topPredictionsJson) {
            try {
                topPredictions = JSON.parse(h.topPredictionsJson);
            } catch (_) {}
        }
        return {
            scanId: h.id,
            selectedCrop: h.selectedCrop,
            predictedCrop: h.predictedCrop,
            predictedDisease: h.predictedDisease,
            modelLabel: h.modelLabel,
            confidence: h.confidence,
            healthStatus: h.healthStatus,
            lowConfidence: h.lowConfidence,
            demoMode: h.demoMode,
            imageUrl: h.imageUrl,
            savedToDatabase: true,
            diseaseInfo: h.diseaseInfo,
            topPredictions
        };
    }

    function renderResult(data, alertEl) {
        const t = window.AgriCare.t;
        const trCrop = window.AgriCare.translateCrop;
        const trDisease = window.AgriCare.translateDisease;

        const imgEl = document.getElementById('res-image');
        imgEl.src = data.imageUrl || 'assets/images/crops/tomato.png';
        imgEl.onerror = () => { imgEl.src = 'assets/images/crops/tomato.png'; };

        const selCrop = trCrop(data.selectedCrop || 'Other / Unknown');
        const predCrop = trCrop(data.predictedCrop || 'Unknown');
        const predDisease = trDisease(data.predictedDisease || 'Uncertain Identification');

        document.getElementById('res-crop-selected').textContent = t('results.selectedCrop', { crop: selCrop });
        document.getElementById('res-db-badge').textContent = data.savedToDatabase
            ? t('results.savedDb', { id: data.scanId })
            : t('results.sessionPreview');

        document.getElementById('res-status-badge').innerHTML = window.AgriCare.statusBadgeHtml(data.healthStatus);
        document.getElementById('res-crop-pill').textContent = t('results.cropPill', { crop: predCrop });
        document.getElementById('res-disease-name').textContent = predDisease;

        if (data.lowConfidence || data.healthStatus === 'UNCERTAIN') {
            document.getElementById('res-message').textContent = t('results.lowConfMsg');
        } else if (data.healthStatus === 'HEALTHY') {
            document.getElementById('res-message').textContent = t('results.msgHealthy');
        } else {
            document.getElementById('res-message').textContent = t('results.msgDiseased', {
                crop: predCrop,
                disease: predDisease
            });
        }

        const conf = Number(data.confidence || 0).toFixed(1);
        document.getElementById('res-confidence-text').textContent = `${conf}%`;
        const bar = document.getElementById('res-confidence-bar');
        setTimeout(() => {
            bar.style.width = `${Math.min(100, Math.max(0, Number(data.confidence || 0)))}%`;
        }, 60);

        if (data.demoMode) {
            alertEl.className = 'alert-banner warning';
            alertEl.innerHTML = `<i data-lucide="info" width="20" height="20"></i><div><strong>${window.AgriCare.escapeHtml(t('results.demoTitle'))}</strong> ${window.AgriCare.escapeHtml(t('results.demoMsg'))}</div>`;
            alertEl.style.display = 'flex';
        } else {
            alertEl.style.display = 'none';
        }

        const lowConfBanner = document.getElementById('res-low-conf-banner');
        lowConfBanner.style.display = (data.lowConfidence || data.healthStatus === 'UNCERTAIN') ? 'flex' : 'none';

        const candList = document.getElementById('res-candidates-list');
        if (data.topPredictions && data.topPredictions.length > 0) {
            document.getElementById('res-top-candidates').style.display = 'block';
            candList.innerHTML = data.topPredictions.map(c => `
                <div style="display:flex;justify-content:space-between;align-items:center;padding:0.45rem 0.75rem;border-radius:10px;background:var(--bg-subtle);font-size:0.86rem;">
                    <span><strong>${window.AgriCare.escapeHtml(trCrop(c.cropName))}</strong> — ${window.AgriCare.escapeHtml(trDisease(c.diseaseName))}</span>
                    <span style="font-weight:700;color:var(--primary);">${Number(c.confidence).toFixed(1)}%</span>
                </div>
            `).join('');
        } else {
            document.getElementById('res-top-candidates').style.display = 'none';
        }

        const detailsGrid = document.getElementById('res-details-grid');
        const info = data.diseaseInfo;
        const exploreLink = document.getElementById('res-explore-link');
        if (info && !data.lowConfidence) {
            detailsGrid.style.display = 'grid';
            document.getElementById('res-description').textContent = info.fullDescription || info.shortDescription;
            document.getElementById('res-symptoms').textContent = info.symptoms;
            document.getElementById('res-causes').textContent = info.causes;
            document.getElementById('res-treatment').textContent = info.treatmentPractices;
            document.getElementById('res-prevention').textContent = info.preventionTechniques;
            document.getElementById('res-expert').textContent = info.expertConsultationGuide;
            exploreLink.href = `explore.html?crop=${encodeURIComponent(info.cropName)}&slug=${encodeURIComponent(info.slug)}`;
        } else {
            detailsGrid.style.display = 'none';
            exploreLink.href = `explore.html?crop=${encodeURIComponent(data.predictedCrop || 'ALL')}`;
        }
    }
})();
