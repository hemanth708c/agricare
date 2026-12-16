/**
 * AgriCare Disease Explorer — Live search, crop/health filters, and detail modal
 */
(function () {
    let loadedDiseases = [];
    let activeModalItem = null;
    let debounceTimer = null;

    document.addEventListener('DOMContentLoaded', () => {
        const searchInput = document.getElementById('explore-search');
        const cropSelect = document.getElementById('explore-crop');
        const healthSelect = document.getElementById('explore-health');
        const modal = document.getElementById('disease-modal');

        const params = new URLSearchParams(window.location.search);
        if (params.get('crop')) {
            cropSelect.value = params.get('crop');
        }
        const initialSlug = params.get('slug');

        const triggerLoad = () => loadDiseases(cropSelect.value, searchInput.value, healthSelect.value, initialSlug);

        searchInput.addEventListener('input', () => {
            clearTimeout(debounceTimer);
            debounceTimer = setTimeout(triggerLoad, 220);
        });
        cropSelect.addEventListener('change', triggerLoad);
        healthSelect.addEventListener('change', triggerLoad);

        document.getElementById('close-modal-btn').addEventListener('click', () => {
            activeModalItem = null;
            modal.classList.remove('open');
        });
        document.getElementById('modal-done-btn').addEventListener('click', () => {
            activeModalItem = null;
            modal.classList.remove('open');
        });
        modal.addEventListener('click', (e) => {
            if (e.target === modal) {
                activeModalItem = null;
                modal.classList.remove('open');
            }
        });

        window.addEventListener('agricare:langchange', () => {
            renderDiseaseCards();
            if (activeModalItem && modal.classList.contains('open')) {
                openModal(activeModalItem);
            }
        });

        triggerLoad();
    });

    async function loadDiseases(crop, q, health, autoOpenSlug) {
        const grid = document.getElementById('explore-grid');
        const alertEl = document.getElementById('explore-alert');
        const t = window.AgriCare.t;

        alertEl.style.display = 'none';
        grid.innerHTML = `<div class="glass-card" style="padding:2rem;grid-column:1/-1;text-align:center;">${window.AgriCare.escapeHtml(t('explore.loading'))}</div>`;

        try {
            const url = new URL('api/diseases', window.location.href);
            if (crop && crop !== 'ALL') url.searchParams.set('crop', crop);
            if (q && q.trim()) url.searchParams.set('q', q.trim());
            if (health && health !== 'ALL') url.searchParams.set('health', health);

            const res = await fetch(url.toString(), { credentials: 'same-origin' });
            const json = await res.json();
            if (!res.ok || !json.success) {
                throw new Error(json.error || 'Could not load disease catalog.');
            }

            loadedDiseases = json.data || [];
            renderDiseaseCards();

            if (autoOpenSlug) {
                const match = loadedDiseases.find(d => d.slug === autoOpenSlug);
                if (match) openModal(match);
            }
        } catch (err) {
            grid.innerHTML = '';
            document.getElementById('explore-count').textContent = '';
            alertEl.className = 'alert-banner warning';
            alertEl.innerHTML = `<i data-lucide="database" width="20" height="20"></i><div>${window.AgriCare.escapeHtml(err.message)}</div>`;
            alertEl.style.display = 'flex';
            window.AgriCare.refreshIcons();
        }
    }

    function renderDiseaseCards() {
        const grid = document.getElementById('explore-grid');
        const countEl = document.getElementById('explore-count');
        const t = window.AgriCare.t;
        const trCrop = window.AgriCare.translateCrop;
        const trDisease = window.AgriCare.translateDisease;
        const trSev = window.AgriCare.translateSeverity;

        countEl.textContent = t('explore.showingCount', { count: loadedDiseases.length });

        if (loadedDiseases.length === 0) {
            grid.innerHTML = `<div class="glass-card" style="padding:2.5rem;grid-column:1/-1;text-align:center;">${window.AgriCare.escapeHtml(t('explore.empty'))}</div>`;
            return;
        }

        grid.innerHTML = loadedDiseases.map((d, idx) => {
            const rawImg = d.imagePath || ('assets/images/crops/' + (d.cropName || 'tomato').toLowerCase() + '.png');
            const imgSrc = rawImg.includes('?') ? rawImg : (rawImg + '?v=20261215d');
            return `
            <article class="glass-card interactive crop-card">
                <div class="crop-img-wrap">
                    <img src="${window.AgriCare.escapeHtml(imgSrc)}" alt="${window.AgriCare.escapeHtml(trCrop(d.cropName))}" decoding="async" loading="lazy">
                </div>
                <div class="crop-card-body" style="display:flex;flex-direction:column;flex:1;justify-content:space-between;gap:0.9rem;">
                    <div>
                        <div style="display:flex;justify-content:space-between;align-items:center;gap:0.5rem;margin-bottom:0.5rem;">
                            <span class="crop-badge" style="margin-bottom:0;">${window.AgriCare.escapeHtml(trCrop(d.cropName))}</span>
                            ${d.healthy
                                ? `<span class="status-badge status-healthy">${window.AgriCare.escapeHtml(t('explore.healthyBadge'))}</span>`
                                : `<span class="status-badge status-diseased">${window.AgriCare.escapeHtml(trSev(d.severityLevel))}</span>`}
                        </div>
                        <h2 class="card-title">${window.AgriCare.escapeHtml(trDisease(d.diseaseName))}</h2>
                        <p class="card-text">${window.AgriCare.escapeHtml(d.shortDescription)}</p>
                    </div>
                    <button type="button" class="btn btn-glass btn-sm view-detail-btn" data-index="${idx}">
                        <i data-lucide="info" width="15" height="15"></i>
                        ${window.AgriCare.escapeHtml(t('explore.viewDetails'))}
                    </button>
                </div>
            </article>
        `; }).join('');

        grid.querySelectorAll('.view-detail-btn').forEach(btn => {
            btn.addEventListener('click', () => {
                const item = loadedDiseases[Number(btn.dataset.index)];
                if (item) openModal(item);
            });
        });

        window.AgriCare.refreshIcons();
    }

    function openModal(d) {
        activeModalItem = d;
        const t = window.AgriCare.t;
        const trCrop = window.AgriCare.translateCrop;
        const trDisease = window.AgriCare.translateDisease;
        const trSev = window.AgriCare.translateSeverity;

        document.getElementById('modal-crop-badge').textContent = `${trCrop(d.cropName)} • ${d.healthy ? t('explore.healthyBadge') : trSev(d.severityLevel)}`;
        document.getElementById('modal-disease-title').textContent = trDisease(d.diseaseName);
        document.getElementById('modal-description').textContent = d.fullDescription;
        document.getElementById('modal-symptoms').textContent = d.symptoms;
        document.getElementById('modal-causes').textContent = d.causes;
        document.getElementById('modal-treatment').textContent = d.treatmentPractices;
        document.getElementById('modal-prevention').textContent = d.preventionTechniques;
        document.getElementById('modal-expert').textContent = d.expertConsultationGuide;
        document.getElementById('disease-modal').classList.add('open');
    }
})();
