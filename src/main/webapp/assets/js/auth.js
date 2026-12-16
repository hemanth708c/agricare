/**
 * AgriCare User Authentication Page Logic (Local Account + Sign in with Google)
 */
(function () {
    let googleConfig = { googleEnabled: false, clientId: null };

    document.addEventListener('DOMContentLoaded', () => {
        const tabLogin = document.getElementById('tab-login');
        const tabRegister = document.getElementById('tab-register');
        const loginForm = document.getElementById('login-form');
        const registerForm = document.getElementById('register-form');
        const formsCard = document.getElementById('auth-forms-card');
        const profileCard = document.getElementById('auth-profile-card');
        const alertEl = document.getElementById('auth-alert');

        function showAlert(msg, type = 'error') {
            alertEl.className = `alert-banner ${type}`;
            alertEl.innerHTML = `<i data-lucide="${type === 'success' ? 'check-circle-2' : (type === 'warning' ? 'info' : 'alert-circle')}" width="18" height="18"></i><div>${window.AgriCare.escapeHtml(msg)}</div>`;
            alertEl.style.display = 'flex';
            window.AgriCare.refreshIcons();
        }

        tabLogin.addEventListener('click', () => {
            tabLogin.className = 'btn btn-primary btn-sm';
            tabRegister.className = 'btn btn-glass btn-sm';
            loginForm.style.display = 'block';
            registerForm.style.display = 'none';
            alertEl.style.display = 'none';
        });

        tabRegister.addEventListener('click', () => {
            tabRegister.className = 'btn btn-primary btn-sm';
            tabLogin.className = 'btn btn-glass btn-sm';
            registerForm.style.display = 'block';
            loginForm.style.display = 'none';
            alertEl.style.display = 'none';
        });

        async function loadMe() {
            try {
                const res = await fetch('api/auth/me', { credentials: 'same-origin' });
                const json = await res.json();
                if (res.ok && json.success && json.data && json.data.authenticated) {
                    showProfile(json.data.user);
                } else {
                    formsCard.style.display = 'block';
                    profileCard.style.display = 'none';
                }
            } catch (_) {
                formsCard.style.display = 'block';
            }
        }

        function showProfile(user) {
            formsCard.style.display = 'none';
            profileCard.style.display = 'block';
            document.getElementById('profile-name').textContent = user.fullName;
            document.getElementById('profile-email').textContent = user.email;
            document.getElementById('profile-role').textContent = user.role;
            const provEl = document.getElementById('profile-provider');
            if (provEl) {
                if (user.authProvider === 'GOOGLE') {
                    provEl.textContent = 'GOOGLE';
                    provEl.style.display = 'inline-block';
                } else {
                    provEl.style.display = 'none';
                }
            }
            const navBtn = document.getElementById('nav-auth-btn');
            if (navBtn && user.fullName) {
                navBtn.removeAttribute('data-i18n');
                navBtn.textContent = user.fullName.split(' ')[0];
            }
            window.AgriCare.refreshIcons();
        }

        async function handleGoogleCredential(response) {
            alertEl.style.display = 'none';
            const t = window.AgriCare.t;
            try {
                const res = await fetch('api/auth/google', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    credentials: 'same-origin',
                    body: JSON.stringify({ credential: response.credential })
                });
                const json = await res.json();
                if (!res.ok || !json.success) {
                    throw new Error(json.error || 'Google Sign-In failed.');
                }
                showAlert(t('auth.googleSignedInMsg'), 'success');
                showProfile(json.data.user);
            } catch (err) {
                showAlert(err.message);
            }
        }

        function renderGoogleButton() {
            const btnContainer = document.getElementById('google-btn-container');
            const fallbackBtn = document.getElementById('google-fallback-btn');
            const setupNote = document.getElementById('google-setup-note');

            if (!googleConfig.googleEnabled || !googleConfig.clientId) {
                btnContainer.style.display = 'none';
                fallbackBtn.style.display = 'inline-flex';
                setupNote.style.display = 'block';
                return;
            }

            if (window.google && window.google.accounts && window.google.accounts.id) {
                btnContainer.style.display = 'flex';
                fallbackBtn.style.display = 'none';
                setupNote.style.display = 'none';
                btnContainer.innerHTML = '';

                const targetWidth = Math.min(400, Math.max(240, Math.floor(btnContainer.clientWidth || 400)));
                window.google.accounts.id.initialize({
                    client_id: googleConfig.clientId,
                    callback: handleGoogleCredential
                });
                window.google.accounts.id.renderButton(btnContainer, {
                    type: 'standard',
                    theme: 'outline',
                    size: 'large',
                    text: 'continue_with',
                    shape: 'rectangular',
                    logo_alignment: 'center',
                    width: targetWidth
                });
            } else {
                // Retry briefly while gsi/client async script loads
                let attempts = 0;
                const timer = setInterval(() => {
                    attempts++;
                    if (window.google && window.google.accounts && window.google.accounts.id) {
                        clearInterval(timer);
                        renderGoogleButton();
                    } else if (attempts >= 20) {
                        clearInterval(timer);
                        btnContainer.style.display = 'none';
                        fallbackBtn.style.display = 'inline-flex';
                    }
                }, 150);
            }
        }

        async function initGoogleAuth() {
            const fallbackBtn = document.getElementById('google-fallback-btn');
            fallbackBtn.addEventListener('click', () => {
                showAlert(window.AgriCare.t('auth.googleNotConfigured'), 'warning');
            });

            try {
                const res = await fetch('api/auth/google-config', { credentials: 'same-origin' });
                const json = await res.json();
                if (res.ok && json.success && json.data) {
                    googleConfig = json.data;
                }
            } catch (_) {}

            renderGoogleButton();
        }

        window.addEventListener('agricare:themechange', () => {
            if (googleConfig.googleEnabled && googleConfig.clientId) {
                renderGoogleButton();
            }
        });

        loginForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            alertEl.style.display = 'none';
            const t = window.AgriCare.t;
            try {
                const res = await fetch('api/auth/login', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    credentials: 'same-origin',
                    body: JSON.stringify({
                        email: document.getElementById('login-email').value.trim(),
                        password: document.getElementById('login-password').value
                    })
                });
                const json = await res.json();
                if (!res.ok || !json.success) {
                    throw new Error(json.error || 'Sign-in failed.');
                }
                showAlert(t('auth.signedInMsg'), 'success');
                showProfile(json.data.user);
            } catch (err) {
                showAlert(err.message);
            }
        });

        registerForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            alertEl.style.display = 'none';
            const t = window.AgriCare.t;
            try {
                const res = await fetch('api/auth/register', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    credentials: 'same-origin',
                    body: JSON.stringify({
                        fullName: document.getElementById('reg-name').value.trim(),
                        email: document.getElementById('reg-email').value.trim(),
                        role: document.getElementById('reg-role').value,
                        password: document.getElementById('reg-password').value
                    })
                });
                const json = await res.json();
                if (!res.ok || !json.success) {
                    throw new Error(json.error || 'Registration failed.');
                }
                showAlert(t('auth.registeredMsg'), 'success');
                showProfile(json.data.user);
            } catch (err) {
                showAlert(err.message);
            }
        });

        document.getElementById('logout-btn').addEventListener('click', async () => {
            await fetch('api/auth/logout', { method: 'POST', credentials: 'same-origin' });
            window.location.reload();
        });

        loadMe();
        initGoogleAuth();
    });
})();
