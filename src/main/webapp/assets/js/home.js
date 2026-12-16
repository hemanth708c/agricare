/**
 * AgriCare Homepage Logic — GSAP entrance animations & live backend statistics
 */
(function () {
    let lastStatsData = null;
    let statsFailed = false;

    function animateCounter(el, target) {
        if (!el) return;
        const num = Number(target);
        if (isNaN(num)) {
            el.textContent = '—';
            return;
        }
        if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) {
            el.textContent = String(num);
            return;
        }
        const duration = 700;
        const start = performance.now();
        function step(now) {
            const progress = Math.min(1, (now - start) / duration);
            const eased = 1 - Math.pow(1 - progress, 3);
            el.textContent = String(Math.round(num * eased));
            if (progress < 1) {
                requestAnimationFrame(step);
            }
        }
        requestAnimationFrame(step);
    }

    function renderStatsText() {
        const noteEl = document.getElementById('stat-system-note');
        const heroStatusEl = document.getElementById('hero-engine-status');
        const t = window.AgriCare.t;

        if (statsFailed) {
            if (noteEl) noteEl.textContent = t('home.statsOffline');
            return;
        }
        if (!lastStatsData) return;

        const d = lastStatsData;
        if (heroStatusEl) {
            heroStatusEl.textContent = d.modelLoaded ? t('home.pill2Active') : t('home.pill2Fallback');
        }
        if (noteEl) {
            noteEl.textContent = `${d.modelStatus} • ${d.databaseConnected ? 'MySQL' : 'DB Offline'}`;
        }
    }

    async function loadLiveStats() {
        const classesEl = document.getElementById('stat-model-classes');
        const cropsEl = document.getElementById('stat-primary-crops');
        const diseasesEl = document.getElementById('stat-db-diseases');
        const scansEl = document.getElementById('stat-total-scans');

        try {
            const res = await fetch('api/stats', { credentials: 'same-origin' });
            const json = await res.json();
            if (!res.ok || !json.success) {
                throw new Error('Stats endpoint unavailable');
            }
            const d = json.data;
            lastStatsData = d;
            statsFailed = false;
            if (d.modelClasses) animateCounter(classesEl, d.modelClasses);
            animateCounter(cropsEl, d.primaryCropsCount || 6);

            if (d.databaseConnected) {
                animateCounter(diseasesEl, d.totalDiseases);
                animateCounter(scansEl, d.totalScans);
            } else {
                diseasesEl.textContent = 'DB Offline';
                scansEl.textContent = 'DB Offline';
            }
            renderStatsText();
        } catch (err) {
            statsFailed = true;
            renderStatsText();
        }
    }

    window.addEventListener('agricare:langchange', renderStatsText);

    document.addEventListener('DOMContentLoaded', () => {
        if (window.gsap && !window.matchMedia('(prefers-reduced-motion: reduce)').matches) {
            gsap.from('.hero-copy > *', {
                y: 22,
                opacity: 0,
                duration: 0.7,
                stagger: 0.09,
                ease: 'power3.out'
            });
            gsap.from('.hero-visual-wrapper', {
                scale: 0.96,
                opacity: 0,
                duration: 0.85,
                delay: 0.15,
                ease: 'power3.out'
            });
        }
        loadLiveStats();
    });
})();
