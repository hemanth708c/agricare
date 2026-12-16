/**
 * AgriCare Contact Form Submission Handler
 */
(function () {
    document.addEventListener('DOMContentLoaded', () => {
        const form = document.getElementById('contact-form');
        const submitBtn = document.getElementById('contact-submit-btn');
        const alertEl = document.getElementById('contact-alert');

        function showAlert(message, type) {
            alertEl.className = `alert-banner ${type}`;
            alertEl.innerHTML = `<i data-lucide="${type === 'success' ? 'check-circle-2' : 'alert-circle'}" width="18" height="18"></i><div>${window.AgriCare.escapeHtml(message)}</div>`;
            alertEl.style.display = 'flex';
            window.AgriCare.refreshIcons();
        }

        form.addEventListener('submit', async (e) => {
            e.preventDefault();
            alertEl.style.display = 'none';
            const t = window.AgriCare.t;

            const payload = {
                name: document.getElementById('contact-name').value.trim(),
                email: document.getElementById('contact-email').value.trim(),
                subject: document.getElementById('contact-subject').value.trim(),
                message: document.getElementById('contact-message').value.trim()
            };

            if (payload.name.length < 2) {
                showAlert(t('contact.errName'), 'error');
                return;
            }
            if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(payload.email)) {
                showAlert(t('contact.errEmail'), 'error');
                return;
            }
            if (payload.subject.length < 3) {
                showAlert(t('contact.errSubject'), 'error');
                return;
            }
            if (payload.message.length < 10) {
                showAlert(t('contact.errMsg'), 'error');
                return;
            }

            submitBtn.disabled = true;
            try {
                const res = await fetch('api/contact', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify(payload),
                    credentials: 'same-origin'
                });
                const json = await res.json();
                if (!res.ok || !json.success) {
                    throw new Error(json.error || 'Failed to save message.');
                }
                showAlert(json.data.message, 'success');
                form.reset();
            } catch (err) {
                showAlert(err.message || 'Unable to submit inquiry.', 'error');
            } finally {
                submitBtn.disabled = false;
            }
        });
    });
})();
