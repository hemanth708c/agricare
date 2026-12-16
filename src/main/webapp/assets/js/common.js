/**
 * AgriCare Shared Navigation, Theme Management, Language Switcher, Scroll Reveal, and API Helpers
 */
(function () {
    const THEME_KEY = 'agricare_theme';
    const ASSET_VERSION = '20261215';

    const FALLBACK_TEXT = {
        'nav.home': 'Home',
        'nav.detect': 'Detect Disease',
        'nav.explore': 'Explore Diseases',
        'nav.history': 'Scan History',
        'nav.about': 'About',
        'nav.contact': 'Contact',
        'nav.getStarted': 'Get Started',
        'nav.accountSignIn': 'Account / Sign In',
        'nav.signedInAs': 'Signed in as {email}',
        'theme.toDark': 'Switch to Dark Mode',
        'theme.toLight': 'Switch to Light Mode',
        'lang.buttonTitle': 'Change Language',
        'footer.desc': 'AI-assisted plant leaf disease screening and responsible crop care guidance powered by Java Servlets, ONNX Runtime, and MySQL.',
        'footer.platform': 'Platform',
        'footer.docs': 'Documentation & Help',
        'footer.howWorks': 'How AgriCare Works',
        'footer.limitations': 'Diagnostic Limitations',
        'footer.support': 'Contact & Support',
        'footer.copy': '© 2026 AgriCare Engineering Project. Built for educational & early screening decision support.',
        'footer.notice': 'Advisory Notice: Visual leaf scans do not replace laboratory or agronomist confirmation.',
        'status.healthy': 'Healthy',
        'status.uncertain': 'Uncertain',
        'status.diseased': 'Possible Disease'
    };

    function tr(key, vars) {
        if (window.AgriCareI18n) {
            return window.AgriCareI18n.t(key, vars);
        }
        let text = FALLBACK_TEXT[key] !== undefined ? FALLBACK_TEXT[key] : key;
        if (vars) {
            Object.keys(vars).forEach((k) => {
                text = text.replace(new RegExp('\\{' + k + '\\}', 'g'), String(vars[k]));
            });
        }
        return text;
    }

    function ensureI18nLoaded(onReady) {
        if (window.AgriCareI18n) {
            onReady();
            return;
        }
        const script = document.createElement('script');
        script.src = 'assets/js/i18n.js?v=' + ASSET_VERSION;
        script.onload = onReady;
        script.onerror = onReady;
        document.head.appendChild(script);
    }

    function getInitialTheme() {
        const stored = localStorage.getItem(THEME_KEY);
        if (stored === 'light' || stored === 'dark') {
            return stored;
        }
        return window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches
            ? 'dark'
            : 'light';
    }

    function applyTheme(theme) {
        document.documentElement.setAttribute('data-theme', theme);
        document.documentElement.style.backgroundColor = theme === 'dark' ? '#08120D' : '#F7FAF5';
        document.documentElement.style.colorScheme = theme;
        localStorage.setItem(THEME_KEY, theme);
        const btn = document.getElementById('theme-toggle-btn');
        if (btn) {
            const label = theme === 'dark' ? tr('theme.toLight') : tr('theme.toDark');
            btn.setAttribute('aria-label', label);
            btn.setAttribute('title', label);
            btn.innerHTML = theme === 'dark'
                ? '<i data-lucide="sun" width="18" height="18"></i>'
                : '<i data-lucide="moon" width="18" height="18"></i>';
            if (window.lucide) {
                window.lucide.createIcons();
            }
        }
        window.dispatchEvent(new CustomEvent('agricare:themechange', { detail: { theme } }));
    }

    // Enable smooth theme transitions only after initial paint so page loads never flash
    requestAnimationFrame(() => {
        requestAnimationFrame(() => {
            document.documentElement.classList.add('theme-transitions');
        });
    });

    const initialTheme = getInitialTheme();
    document.documentElement.setAttribute('data-theme', initialTheme);

    function currentPageName() {
        const path = window.location.pathname;
        const last = path.substring(path.lastIndexOf('/') + 1) || 'index.html';
        return last;
    }

    function renderNavigation() {
        const activePage = currentPageName();
        const navItems = [
            { href: 'index.html', key: 'nav.home' },
            { href: 'detect.html', key: 'nav.detect' },
            { href: 'explore.html', key: 'nav.explore' },
            { href: 'history.html', key: 'nav.history' },
            { href: 'about.html', key: 'nav.about' },
            { href: 'contact.html', key: 'nav.contact' }
        ];

        const header = document.getElementById('site-header');
        if (!header) return;

        const linksHtml = navItems.map(item => {
            const isActive = activePage === item.href || (activePage === 'results.html' && item.href === 'detect.html');
            return `<a class="nav-link ${isActive ? 'active' : ''}" href="${item.href}" data-i18n="${item.key}">${escapeHtml(tr(item.key))}</a>`;
        }).join('');

        const mobileLinksHtml = navItems.map(item => {
            const isActive = activePage === item.href;
            return `<a class="nav-link ${isActive ? 'active' : ''}" href="${item.href}" data-i18n="${item.key}">${escapeHtml(tr(item.key))}</a>`;
        }).join('');

        const i18n = window.AgriCareI18n;
        const currentLang = i18n ? i18n.getLang() : (localStorage.getItem('agricare_lang') || 'en');
        const langs = i18n ? i18n.LANGUAGES : [
            { code: 'en', name: 'English', nativeName: 'English', short: 'EN' },
            { code: 'kn', name: 'Kannada', nativeName: 'ಕನ್ನಡ', short: 'ಕ' },
            { code: 'hi', name: 'Hindi', nativeName: 'हिन्दी', short: 'हि' },
            { code: 'te', name: 'Telugu', nativeName: 'తెలుగు', short: 'తె' },
            { code: 'ta', name: 'Tamil', nativeName: 'தமிழ்', short: 'த' }
        ];
        const activeLangObj = langs.find(l => l.code === currentLang) || langs[0];

        const langOptionsHtml = langs.map(l => `
            <button type="button" class="lang-option ${l.code === currentLang ? 'active' : ''}" data-lang="${l.code}">
                <span>${escapeHtml(l.nativeName)}</span>
                <span style="font-size:0.76rem;opacity:0.75;">${escapeHtml(l.name)}</span>
            </button>
        `).join('');

        header.innerHTML = `
            <div class="container nav-inner">
                <a class="brand-logo" href="index.html">
                    <span class="brand-mark">
                        <i data-lucide="sprout" width="20" height="20"></i>
                    </span>
                    <span>AgriCare</span>
                </a>
                <nav class="nav-links" aria-label="Primary Navigation">
                    ${linksHtml}
                </nav>
                <div class="nav-actions">
                    <div class="lang-switcher" id="lang-switcher">
                        <button id="lang-toggle-btn" class="lang-toggle" type="button"
                                aria-haspopup="true" aria-expanded="false"
                                aria-label="${escapeHtml(tr('lang.buttonTitle'))}"
                                title="${escapeHtml(tr('lang.buttonTitle'))}">
                            <i data-lucide="languages" width="17" height="17"></i>
                            <span id="lang-current-code">${escapeHtml(activeLangObj.short)}</span>
                        </button>
                        <div id="lang-menu" class="lang-menu" role="menu" aria-label="Select Language">
                            ${langOptionsHtml}
                        </div>
                    </div>
                    <button id="theme-toggle-btn" class="theme-toggle" type="button" aria-label="Toggle theme"></button>
                    <a id="nav-auth-btn" class="btn btn-primary btn-sm" href="auth.html" data-i18n="nav.getStarted">${escapeHtml(tr('nav.getStarted'))}</a>
                    <button id="mobile-menu-btn" class="mobile-menu-btn" type="button" aria-label="Open navigation menu" aria-expanded="false">
                        <i data-lucide="menu" width="20" height="20"></i>
                    </button>
                </div>
            </div>
            <div id="mobile-drawer" class="mobile-drawer" aria-label="Mobile Navigation">
                ${mobileLinksHtml}
                <a class="nav-link ${activePage === 'auth.html' ? 'active' : ''}" href="auth.html" data-i18n="nav.accountSignIn">${escapeHtml(tr('nav.accountSignIn'))}</a>
            </div>
        `;

        applyTheme(getInitialTheme());

        const toggleBtn = document.getElementById('theme-toggle-btn');
        if (toggleBtn) {
            toggleBtn.addEventListener('click', () => {
                const next = document.documentElement.getAttribute('data-theme') === 'dark' ? 'light' : 'dark';
                applyTheme(next);
            });
        }

        const langBtn = document.getElementById('lang-toggle-btn');
        const langMenu = document.getElementById('lang-menu');
        if (langBtn && langMenu) {
            langBtn.addEventListener('click', (e) => {
                e.stopPropagation();
                const open = langMenu.classList.toggle('open');
                langBtn.setAttribute('aria-expanded', String(open));
            });

            langMenu.querySelectorAll('.lang-option').forEach(opt => {
                opt.addEventListener('click', () => {
                    const code = opt.getAttribute('data-lang');
                    langMenu.classList.remove('open');
                    langBtn.setAttribute('aria-expanded', 'false');
                    if (code) {
                        ensureI18nLoaded(() => {
                            if (window.AgriCareI18n) {
                                window.AgriCareI18n.setLang(code);
                            }
                        });
                    }
                });
            });

            document.addEventListener('click', (e) => {
                if (!langMenu.contains(e.target) && e.target !== langBtn) {
                    langMenu.classList.remove('open');
                    langBtn.setAttribute('aria-expanded', 'false');
                }
            });
        }

        const mobileBtn = document.getElementById('mobile-menu-btn');
        const drawer = document.getElementById('mobile-drawer');
        if (mobileBtn && drawer) {
            mobileBtn.addEventListener('click', () => {
                const isOpen = drawer.classList.toggle('open');
                mobileBtn.setAttribute('aria-expanded', String(isOpen));
            });
        }

        let wasScrolled = null;
        const onScroll = () => {
            const isScrolled = window.scrollY > 18;
            if (isScrolled !== wasScrolled) {
                wasScrolled = isScrolled;
                header.classList.toggle('scrolled', isScrolled);
            }
        };
        window.addEventListener('scroll', onScroll, { passive: true });
        onScroll();

        updateAuthButton();
    }

    function updateLangButtonState() {
        const i18n = window.AgriCareI18n;
        if (!i18n) return;
        const code = i18n.getLang();
        const activeLangObj = i18n.LANGUAGES.find(l => l.code === code) || i18n.LANGUAGES[0];
        const codeEl = document.getElementById('lang-current-code');
        const langBtn = document.getElementById('lang-toggle-btn');
        if (codeEl) codeEl.textContent = activeLangObj.short;
        if (langBtn) {
            langBtn.setAttribute('title', tr('lang.buttonTitle'));
            langBtn.setAttribute('aria-label', tr('lang.buttonTitle'));
        }
        document.querySelectorAll('#lang-menu .lang-option').forEach(opt => {
            opt.classList.toggle('active', opt.getAttribute('data-lang') === code);
        });
        const themeBtn = document.getElementById('theme-toggle-btn');
        if (themeBtn) {
            const theme = document.documentElement.getAttribute('data-theme');
            const label = theme === 'dark' ? tr('theme.toLight') : tr('theme.toDark');
            themeBtn.setAttribute('aria-label', label);
            themeBtn.setAttribute('title', label);
        }
    }

    async function updateAuthButton() {
        const authBtn = document.getElementById('nav-auth-btn');
        if (!authBtn) return;
        try {
            const res = await fetch('api/auth/me', { credentials: 'same-origin' });
            if (!res.ok) return;
            const json = await res.json();
            if (json.success && json.data && json.data.authenticated && json.data.user) {
                const firstName = json.data.user.fullName.split(' ')[0];
                authBtn.removeAttribute('data-i18n');
                authBtn.textContent = firstName;
                authBtn.title = tr('nav.signedInAs', { email: json.data.user.email });
            }
        } catch (_) {}
    }

    function renderFooter() {
        const footer = document.getElementById('site-footer');
        if (!footer) return;
        footer.innerHTML = `
            <div class="container">
                <div class="footer-grid">
                    <div>
                        <a class="brand-logo" href="index.html" style="margin-bottom:0.85rem;">
                            <span class="brand-mark"><i data-lucide="sprout" width="18" height="18"></i></span>
                            <span>AgriCare</span>
                        </a>
                        <p class="card-text" style="max-width:340px;" data-i18n="footer.desc">
                            ${escapeHtml(tr('footer.desc'))}
                        </p>
                    </div>
                    <div>
                        <h4 style="margin-bottom:0.75rem;" data-i18n="footer.platform">${escapeHtml(tr('footer.platform'))}</h4>
                        <div style="display:flex;flex-direction:column;gap:0.45rem;color:var(--text-secondary);font-size:0.92rem;">
                            <a href="detect.html" data-i18n="nav.detect">${escapeHtml(tr('nav.detect'))}</a>
                            <a href="explore.html" data-i18n="nav.explore">${escapeHtml(tr('nav.explore'))}</a>
                            <a href="history.html" data-i18n="nav.history">${escapeHtml(tr('nav.history'))}</a>
                            <a href="auth.html" data-i18n="nav.accountSignIn">${escapeHtml(tr('nav.accountSignIn'))}</a>
                        </div>
                    </div>
                    <div>
                        <h4 style="margin-bottom:0.75rem;" data-i18n="footer.docs">${escapeHtml(tr('footer.docs'))}</h4>
                        <div style="display:flex;flex-direction:column;gap:0.45rem;color:var(--text-secondary);font-size:0.92rem;">
                            <a href="about.html" data-i18n="footer.howWorks">${escapeHtml(tr('footer.howWorks'))}</a>
                            <a href="about.html#limitations" data-i18n="footer.limitations">${escapeHtml(tr('footer.limitations'))}</a>
                            <a href="contact.html" data-i18n="footer.support">${escapeHtml(tr('footer.support'))}</a>
                        </div>
                    </div>
                </div>
                <div class="footer-bottom">
                    <span data-i18n="footer.copy">${escapeHtml(tr('footer.copy'))}</span>
                    <span data-i18n="footer.notice">${escapeHtml(tr('footer.notice'))}</span>
                </div>
            </div>
        `;
        if (window.lucide) {
            window.lucide.createIcons();
        }
    }

    function initScrollReveals() {
        const els = document.querySelectorAll('.reveal');
        if (!els.length) return;

        if (window.matchMedia('(prefers-reduced-motion: reduce)').matches || !('IntersectionObserver' in window)) {
            els.forEach(el => el.classList.add('visible', 'revealed'));
            return;
        }

        const observer = new IntersectionObserver((entries) => {
            let batchIndex = 0;
            entries.forEach(entry => {
                if (entry.isIntersecting) {
                    const el = entry.target;
                    const delay = Math.min(batchIndex * 55, 220);
                    batchIndex++;
                    el.style.transitionDelay = delay + 'ms';
                    el.classList.add('visible');
                    setTimeout(() => {
                        el.style.transitionDelay = '';
                        el.classList.add('revealed');
                    }, 580 + delay);
                    observer.unobserve(el);
                }
            });
        }, { threshold: 0.06, rootMargin: '0px 0px -40px 0px' });

        els.forEach(el => observer.observe(el));
    }

    function escapeHtml(value) {
        if (value === null || value === undefined) return '';
        return String(value)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }

    function formatDate(isoOrString) {
        if (!isoOrString) return '—';
        const d = new Date(isoOrString);
        if (isNaN(d.getTime())) return String(isoOrString);
        return d.toLocaleString(undefined, {
            year: 'numeric',
            month: 'short',
            day: 'numeric',
            hour: '2-digit',
            minute: '2-digit'
        });
    }

    function statusBadgeHtml(healthStatus) {
        if (healthStatus === 'HEALTHY') {
            return `<span class="status-badge status-healthy"><i data-lucide="check-circle-2" width="14" height="14"></i> ${escapeHtml(tr('status.healthy'))}</span>`;
        }
        if (healthStatus === 'UNCERTAIN') {
            return `<span class="status-badge status-uncertain"><i data-lucide="alert-triangle" width="14" height="14"></i> ${escapeHtml(tr('status.uncertain'))}</span>`;
        }
        return `<span class="status-badge status-diseased"><i data-lucide="alert-octagon" width="14" height="14"></i> ${escapeHtml(tr('status.diseased'))}</span>`;
    }

    window.AgriCare = {
        escapeHtml,
        formatDate,
        statusBadgeHtml,
        t: tr,
        translateCrop: (c) => (window.AgriCareI18n ? window.AgriCareI18n.translateCrop(c) : c),
        translateDisease: (d) => (window.AgriCareI18n ? window.AgriCareI18n.translateDisease(d) : d),
        translateSeverity: (s) => (window.AgriCareI18n ? window.AgriCareI18n.translateSeverity(s) : s),
        refreshIcons: () => { if (window.lucide) window.lucide.createIcons(); }
    };

    window.addEventListener('agricare:langchange', () => {
        updateLangButtonState();
    });

    document.addEventListener('DOMContentLoaded', () => {
        ensureI18nLoaded(() => {
            renderNavigation();
            renderFooter();
            if (window.AgriCareI18n) {
                window.AgriCareI18n.applyTranslations();
                updateLangButtonState();
            }
            initScrollReveals();
            if (window.lucide) {
                window.lucide.createIcons();
            }
            window.dispatchEvent(new CustomEvent('agricare:langchange', {
                detail: { lang: window.AgriCareI18n ? window.AgriCareI18n.getLang() : 'en' }
            }));
        });
    });
})();
