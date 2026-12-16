/**
 * AgriCare Scan History Page — MySQL-backed listing, filtering, sorting, and deletion
 */
(function () {
    let viewMode = (typeof window !== 'undefined' && window.innerWidth <= 768) ? 'grid' : 'table';
    let scans = [];
    let debounceTimer = null;
    let pendingDeleteId = null;

    document.addEventListener('DOMContentLoaded', () => {
        const searchEl = document.getElementById('history-search');
        const cropEl = document.getElementById('history-crop');
        const sortEl = document.getElementById('history-sort');
        const gridBtn = document.getElementById('view-grid-btn');
        const tableBtn = document.getElementById('view-table-btn');

        if (viewMode === 'grid') {
            gridBtn.className = 'btn btn-primary btn-sm';
            tableBtn.className = 'btn btn-glass btn-sm';
        }

        const deleteModal = document.getElementById('delete-confirm-modal');
        const cancelDeleteBtn = document.getElementById('cancel-delete-btn');
        const confirmDeleteBtn = document.getElementById('confirm-delete-btn');
        if (deleteModal && cancelDeleteBtn && confirmDeleteBtn) {
            const closeDeleteModal = () => {
                deleteModal.classList.remove('open');
                pendingDeleteId = null;
            };
            cancelDeleteBtn.addEventListener('click', closeDeleteModal);
            deleteModal.addEventListener('click', (e) => {
                if (e.target === deleteModal) closeDeleteModal();
            });
            confirmDeleteBtn.addEventListener('click', () => {
                if (pendingDeleteId !== null) {
                    const idToDelete = pendingDeleteId;
                    closeDeleteModal();
                    executeDeleteScan(idToDelete);
                }
            });
        }

        const refresh = () => loadHistory(cropEl.value, searchEl.value, sortEl.value);

        searchEl.addEventListener('input', () => {
            clearTimeout(debounceTimer);
            debounceTimer = setTimeout(refresh, 220);
        });
        cropEl.addEventListener('change', refresh);
        sortEl.addEventListener('change', refresh);

        gridBtn.addEventListener('click', () => {
            viewMode = 'grid';
            gridBtn.className = 'btn btn-primary btn-sm';
            tableBtn.className = 'btn btn-glass btn-sm';
            renderScans();
        });
        tableBtn.addEventListener('click', () => {
            viewMode = 'table';
            tableBtn.className = 'btn btn-primary btn-sm';
            gridBtn.className = 'btn btn-glass btn-sm';
            renderScans();
        });

        window.addEventListener('agricare:langchange', renderScans);

        refresh();
    });

    async function loadHistory(crop, q, sort) {
        const container = document.getElementById('history-container');
        const alertEl = document.getElementById('history-alert');
        const t = window.AgriCare.t;
        alertEl.style.display = 'none';
        container.innerHTML = `<div class="glass-card" style="padding:2rem;text-align:center;">${window.AgriCare.escapeHtml(t('history.loading'))}</div>`;

        try {
            const url = new URL('api/history', window.location.href);
            if (crop && crop !== 'ALL') url.searchParams.set('crop', crop);
            if (q && q.trim()) url.searchParams.set('q', q.trim());
            if (sort) url.searchParams.set('sort', sort);

            const res = await fetch(url.toString(), { credentials: 'same-origin' });
            const json = await res.json();
            if (!res.ok || !json.success) {
                throw new Error(json.error || 'Could not load scan history.');
            }
            scans = json.data || [];
            renderScans();
        } catch (err) {
            container.innerHTML = '';
            alertEl.className = 'alert-banner warning';
            alertEl.innerHTML = `<i data-lucide="database" width="20" height="20"></i><div>${window.AgriCare.escapeHtml(err.message)}</div>`;
            alertEl.style.display = 'flex';
            window.AgriCare.refreshIcons();
        }
    }

    function renderScans() {
        const container = document.getElementById('history-container');
        const t = window.AgriCare.t;
        const trCrop = window.AgriCare.translateCrop;
        const trDisease = window.AgriCare.translateDisease;

        if (!scans.length) {
            container.innerHTML = `
                <div class="glass-card" style="padding:3rem;text-align:center;">
                    <h2 style="margin-bottom:0.5rem;">${window.AgriCare.escapeHtml(t('history.emptyTitle'))}</h2>
                    <p class="card-text" style="margin-bottom:1.5rem;">${window.AgriCare.escapeHtml(t('history.emptyDesc'))}</p>
                    <a href="detect.html" class="btn btn-primary">${window.AgriCare.escapeHtml(t('history.emptyCta'))}</a>
                </div>
            `;
            return;
        }

        if (viewMode === 'grid') {
            container.innerHTML = `<div class="grid-3">${scans.map(s => `
                <article class="glass-card interactive crop-card">
                    <div class="crop-img-wrap">
                        <img src="${window.AgriCare.escapeHtml(s.imageUrl)}" alt="Scanned leaf">
                    </div>
                    <div class="crop-card-body">
                        <div style="display:flex;justify-content:space-between;align-items:center;gap:0.5rem;margin-bottom:0.5rem;">
                            <span class="crop-badge" style="margin-bottom:0;">${window.AgriCare.escapeHtml(trCrop(s.predictedCrop))}</span>
                            ${window.AgriCare.statusBadgeHtml(s.healthStatus)}
                        </div>
                        <h3 class="card-title">${window.AgriCare.escapeHtml(trDisease(s.predictedDisease))}</h3>
                        <p class="card-text" style="margin-bottom:0.85rem;">
                            ${window.AgriCare.escapeHtml(t('history.confidenceLine'))} <strong>${Number(s.confidence).toFixed(1)}%</strong><br>
                            ${window.AgriCare.escapeHtml(window.AgriCare.formatDate(s.createdAt))}
                        </p>
                        <div style="display:flex;gap:0.55rem;">
                            <a href="results.html?scanId=${s.id}" class="btn btn-glass btn-sm" style="flex:1;">${window.AgriCare.escapeHtml(t('history.openDetails'))}</a>
                            <button type="button" class="btn btn-danger btn-sm delete-scan-btn" data-id="${s.id}" aria-label="Delete scan">
                                <i data-lucide="trash-2" width="15" height="15"></i>
                            </button>
                        </div>
                    </div>
                </article>
            `).join('')}</div>`;
        } else {
            container.innerHTML = `
                <div class="glass-card table-wrap">
                    <table class="data-table">
                        <thead>
                            <tr>
                                <th>${window.AgriCare.escapeHtml(t('history.colLeaf'))}</th>
                                <th>${window.AgriCare.escapeHtml(t('history.colDate'))}</th>
                                <th>${window.AgriCare.escapeHtml(t('history.colCrop'))}</th>
                                <th>${window.AgriCare.escapeHtml(t('history.colDisease'))}</th>
                                <th>${window.AgriCare.escapeHtml(t('history.colConf'))}</th>
                                <th>${window.AgriCare.escapeHtml(t('history.colStatus'))}</th>
                                <th>${window.AgriCare.escapeHtml(t('history.colActions'))}</th>
                            </tr>
                        </thead>
                        <tbody>
                            ${scans.map(s => `
                                <tr>
                                    <td><img class="thumb-img" src="${window.AgriCare.escapeHtml(s.imageUrl)}" alt="Leaf thumbnail"></td>
                                    <td style="font-size:0.88rem;color:var(--text-secondary);">${window.AgriCare.escapeHtml(window.AgriCare.formatDate(s.createdAt))}</td>
                                    <td><strong>${window.AgriCare.escapeHtml(trCrop(s.predictedCrop))}</strong></td>
                                    <td>${window.AgriCare.escapeHtml(trDisease(s.predictedDisease))}</td>
                                    <td><strong>${Number(s.confidence).toFixed(1)}%</strong></td>
                                    <td>${window.AgriCare.statusBadgeHtml(s.healthStatus)}</td>
                                    <td>
                                        <div style="display:flex;gap:0.5rem;">
                                            <a href="results.html?scanId=${s.id}" class="btn btn-glass btn-sm">${window.AgriCare.escapeHtml(t('history.detailsShort'))}</a>
                                            <button type="button" class="btn btn-danger btn-sm delete-scan-btn" data-id="${s.id}" aria-label="Delete scan">
                                                <i data-lucide="trash-2" width="15" height="15"></i>
                                            </button>
                                        </div>
                                    </td>
                                </tr>
                            `).join('')}
                        </tbody>
                    </table>
                </div>
            `;
        }

        container.querySelectorAll('.delete-scan-btn').forEach(btn => {
            btn.addEventListener('click', () => deleteScan(btn.dataset.id));
        });
        window.AgriCare.refreshIcons();
    }

    function deleteScan(id) {
        const deleteModal = document.getElementById('delete-confirm-modal');
        if (deleteModal) {
            pendingDeleteId = id;
            deleteModal.classList.add('open');
            window.AgriCare.refreshIcons();
            return;
        }
        if (!confirm(window.AgriCare.t('history.confirmDelete'))) return;
        executeDeleteScan(id);
    }

    async function executeDeleteScan(id) {
        const alertEl = document.getElementById('history-alert');
        try {
            const res = await fetch(`api/history/${encodeURIComponent(id)}`, {
                method: 'DELETE',
                credentials: 'same-origin'
            });
            const json = await res.json();
            if (!res.ok || !json.success) {
                throw new Error(json.error || 'Failed to delete scan.');
            }
            scans = scans.filter(item => String(item.id) !== String(id));
            renderScans();
        } catch (err) {
            alertEl.className = 'alert-banner error';
            alertEl.innerHTML = `<i data-lucide="alert-circle" width="18" height="18"></i><div>${window.AgriCare.escapeHtml(err.message)}</div>`;
            alertEl.style.display = 'flex';
            window.AgriCare.refreshIcons();
        }
    }
})();
