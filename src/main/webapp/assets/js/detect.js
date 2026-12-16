/**
 * AgriCare Leaf Detection Page Logic
 * Supports Drag & Drop, File Picker, Mobile Capture, WebRTC Camera, Validation, and Multipart Upload.
 */
(function () {
    const MAX_BYTES = 10 * 1024 * 1024;
    const ALLOWED_TYPES = ['image/jpeg', 'image/jpg', 'image/png', 'image/webp'];
    const ALLOWED_EXTS = /\.(jpe?g|png|webp)$/i;

    let selectedFile = null;
    let previewObjectUrl = null;
    let mediaStream = null;
    let lastHealthData = null;
    let healthFailed = false;

    document.addEventListener('DOMContentLoaded', () => {
        const dropzone = document.getElementById('dropzone');
        const fileInput = document.getElementById('leaf-file-input');
        const cameraInput = document.getElementById('camera-file-input');
        const browseBtn = document.getElementById('browse-btn');
        const cameraBtn = document.getElementById('camera-btn');
        const previewBox = document.getElementById('preview-box');
        const previewImg = document.getElementById('preview-img');
        const fileSizeLabel = document.getElementById('file-size-label');
        const fileMetaBadge = document.getElementById('file-meta-badge');
        const removeBtn = document.getElementById('remove-img-btn');
        const changeBtn = document.getElementById('change-img-btn');
        const analyzeBtn = document.getElementById('analyze-btn');
        const loader = document.getElementById('scan-loader');
        const alertEl = document.getElementById('detect-alert');
        const readinessEl = document.getElementById('model-readiness-label');

        const cameraModal = document.getElementById('camera-modal');
        const cameraVideo = document.getElementById('camera-video');
        const cameraCanvas = document.getElementById('camera-canvas');
        const snapBtn = document.getElementById('snap-camera-btn');
        const closeCameraBtn = document.getElementById('close-camera-btn');
        const cancelCameraBtn = document.getElementById('cancel-camera-btn');

        checkModelStatus(readinessEl);
        window.addEventListener('agricare:langchange', () => updateReadinessLabel(readinessEl));

        function showAlert(msg, type = 'error') {
            alertEl.className = `alert-banner ${type}`;
            alertEl.innerHTML = `<i data-lucide="${type === 'error' ? 'alert-circle' : 'info'}" width="18" height="18"></i><div>${window.AgriCare.escapeHtml(msg)}</div>`;
            alertEl.style.display = 'flex';
            window.AgriCare.refreshIcons();
        }

        function clearAlert() {
            alertEl.style.display = 'none';
            alertEl.innerHTML = '';
        }

        function handleFile(file) {
            clearAlert();
            if (!file) return;
            const t = window.AgriCare.t;

            const typeOk = file.type ? ALLOWED_TYPES.includes(file.type.toLowerCase()) : false;
            const extOk = ALLOWED_EXTS.test(file.name || '');
            if (!typeOk && !extOk) {
                showAlert(t('detect.errFormat'));
                return;
            }
            if (file.size === 0) {
                showAlert(t('detect.errEmpty'));
                return;
            }
            if (file.size > MAX_BYTES) {
                showAlert(t('detect.errSize'));
                return;
            }

            selectedFile = file;
            if (previewObjectUrl) {
                URL.revokeObjectURL(previewObjectUrl);
            }
            previewObjectUrl = URL.createObjectURL(file);
            previewImg.src = previewObjectUrl;
            fileSizeLabel.textContent = `${(file.size / (1024 * 1024)).toFixed(2)} MB`;
            fileMetaBadge.textContent = file.name || 'leaf-capture.jpg';

            dropzone.style.display = 'none';
            previewBox.classList.add('visible');
        }

        function resetSelection() {
            selectedFile = null;
            if (previewObjectUrl) {
                URL.revokeObjectURL(previewObjectUrl);
                previewObjectUrl = null;
            }
            fileInput.value = '';
            cameraInput.value = '';
            previewImg.src = '';
            previewBox.classList.remove('visible');
            dropzone.style.display = 'block';
            clearAlert();
        }

        browseBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            fileInput.click();
        });

        dropzone.addEventListener('click', () => fileInput.click());
        dropzone.addEventListener('keydown', (e) => {
            if (e.key === 'Enter' || e.key === ' ') {
                e.preventDefault();
                fileInput.click();
            }
        });

        ['dragenter', 'dragover'].forEach(evt => {
            dropzone.addEventListener(evt, (e) => {
                e.preventDefault();
                dropzone.classList.add('drag-over');
            });
        });
        ['dragleave', 'drop'].forEach(evt => {
            dropzone.addEventListener(evt, (e) => {
                e.preventDefault();
                dropzone.classList.remove('drag-over');
            });
        });
        dropzone.addEventListener('drop', (e) => {
            const files = e.dataTransfer && e.dataTransfer.files;
            if (files && files.length > 0) {
                handleFile(files[0]);
            }
        });

        fileInput.addEventListener('change', () => {
            if (fileInput.files && fileInput.files[0]) {
                handleFile(fileInput.files[0]);
            }
        });
        cameraInput.addEventListener('change', () => {
            if (cameraInput.files && cameraInput.files[0]) {
                handleFile(cameraInput.files[0]);
            }
        });

        changeBtn.addEventListener('click', () => fileInput.click());
        removeBtn.addEventListener('click', resetSelection);

        cameraBtn.addEventListener('click', async (e) => {
            e.stopPropagation();
            clearAlert();
            const isTouchMobile = /Android|iPhone|iPad|iPod/i.test(navigator.userAgent);
            if (isTouchMobile || !navigator.mediaDevices || !navigator.mediaDevices.getUserMedia) {
                cameraInput.click();
                return;
            }
            try {
                mediaStream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: 'environment' } });
                cameraVideo.srcObject = mediaStream;
                cameraModal.classList.add('open');
            } catch (_) {
                cameraInput.click();
            }
        });

        function stopCamera() {
            if (mediaStream) {
                mediaStream.getTracks().forEach(t => t.stop());
                mediaStream = null;
            }
            cameraModal.classList.remove('open');
        }

        closeCameraBtn.addEventListener('click', stopCamera);
        cancelCameraBtn.addEventListener('click', stopCamera);

        snapBtn.addEventListener('click', () => {
            if (!cameraVideo.videoWidth) return;
            cameraCanvas.width = cameraVideo.videoWidth;
            cameraCanvas.height = cameraVideo.videoHeight;
            cameraCanvas.getContext('2d').drawImage(cameraVideo, 0, 0);
            cameraCanvas.toBlob((blob) => {
                if (blob) {
                    const captured = new File([blob], `camera-leaf-${Date.now()}.jpg`, { type: 'image/jpeg' });
                    handleFile(captured);
                }
                stopCamera();
            }, 'image/jpeg', 0.92);
        });

        analyzeBtn.addEventListener('click', async () => {
            const t = window.AgriCare.t;
            if (!selectedFile) {
                showAlert(t('detect.errNoFile'));
                return;
            }
            clearAlert();
            analyzeBtn.disabled = true;
            previewBox.classList.remove('visible');
            loader.classList.add('active');

            try {
                const formData = new FormData();
                formData.append('image', selectedFile);
                formData.append('crop', document.getElementById('crop-select').value);
                formData.append('notes', document.getElementById('scan-notes').value);

                const res = await fetch('api/detect', {
                    method: 'POST',
                    body: formData,
                    credentials: 'same-origin'
                });
                const json = await res.json();

                if (!res.ok || !json.success) {
                    throw new Error(json.error || t('detect.errFailed'));
                }

                const result = json.data;
                sessionStorage.setItem('agricare_last_result', JSON.stringify(result));

                if (result.scanId && result.scanId > 0) {
                    window.location.href = `results.html?scanId=${encodeURIComponent(result.scanId)}`;
                } else {
                    window.location.href = 'results.html';
                }
            } catch (err) {
                loader.classList.remove('active');
                previewBox.classList.add('visible');
                analyzeBtn.disabled = false;
                showAlert(err.message || t('detect.errFailed'));
            }
        });
    });

    function updateReadinessLabel(labelEl) {
        if (!labelEl) return;
        const t = window.AgriCare.t;
        if (healthFailed) {
            labelEl.textContent = t('detect.modelUnavailable');
            return;
        }
        if (!lastHealthData) return;
        labelEl.textContent = lastHealthData.modelLoaded
            ? t('detect.modelReady', { status: lastHealthData.modelStatus })
            : t('detect.modelFallback');
    }

    async function checkModelStatus(labelEl) {
        if (!labelEl) return;
        try {
            const res = await fetch('api/health', { credentials: 'same-origin' });
            const json = await res.json();
            if (json.success && json.data) {
                lastHealthData = json.data;
                healthFailed = false;
                updateReadinessLabel(labelEl);
            }
        } catch (_) {
            healthFailed = true;
            updateReadinessLabel(labelEl);
        }
    }
})();
