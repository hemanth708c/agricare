/**
 * AgriCare Hero 3D Botanical Leaf & Ambient Particle Scene (Three.js)
 * Rich natural chlorophyll shading, satin botanical cuticle, smooth organic contour,
 * interveinal relief, and unchanged hover parallax and idle motion.
 */
(function () {
    document.addEventListener('DOMContentLoaded', () => {
        const canvas = document.getElementById('hero-3d-canvas');
        if (!canvas || typeof THREE === 'undefined') return;

        const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
        const container = canvas.parentElement;
        const width = container.clientWidth || 520;
        const height = container.clientHeight || 480;

        const scene = new THREE.Scene();
        const camera = new THREE.PerspectiveCamera(42, width / height, 0.1, 100);
        camera.position.set(0, 0.35, 5.1);

        const renderer = new THREE.WebGLRenderer({ canvas, alpha: true, antialias: true });
        renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 2));
        renderer.setSize(width, height, false);
        renderer.toneMapping = THREE.ACESFilmicToneMapping;
        renderer.toneMappingExposure = 0.96;

        // Balanced natural lighting so chlorophyll greens stay deep and rich without plastic glare
        const hemiLight = new THREE.HemisphereLight(0xdff7df, 0x071a0e, 0.58);
        scene.add(hemiLight);

        const keyLight = new THREE.DirectionalLight(0xfff6e5, 1.08);
        keyLight.position.set(3.2, 4.4, 3.8);
        scene.add(keyLight);

        const rimLight = new THREE.DirectionalLight(0x5bbf67, 0.72);
        rimLight.position.set(-3.8, -1.0, -3.0);
        scene.add(rimLight);

        const fillLight = new THREE.PointLight(0x2e8b57, 0.32, 10);
        fillLight.position.set(1.5, -1.6, 2.4);
        scene.add(fillLight);

        /**
         * Generates paired Albedo, Bump (veins + interveinal pillowing), and Roughness textures.
         */
        function createLeafTextures(tint) {
            const size = 512;

            const colorCanvas = document.createElement('canvas');
            colorCanvas.width = size;
            colorCanvas.height = size;
            const cCtx = colorCanvas.getContext('2d');

            const bumpCanvas = document.createElement('canvas');
            bumpCanvas.width = size;
            bumpCanvas.height = size;
            const bCtx = bumpCanvas.getContext('2d');

            const roughCanvas = document.createElement('canvas');
            roughCanvas.width = size;
            roughCanvas.height = size;
            const rCtx = roughCanvas.getContext('2d');

            // 1. Deep rich chlorophyll base gradient
            const baseGrad = cCtx.createLinearGradient(0, size, 0, 0);
            baseGrad.addColorStop(0, tint.base);
            baseGrad.addColorStop(0.45, tint.mid);
            baseGrad.addColorStop(0.85, tint.tip);
            baseGrad.addColorStop(1, tint.apex);
            cCtx.fillStyle = baseGrad;
            cCtx.fillRect(0, 0, size, size);

            // Subtle darker margin & center depth (natural pigment density)
            const depthGrad = cCtx.createRadialGradient(size * 0.5, size * 0.48, 25, size * 0.5, size * 0.48, size * 0.55);
            depthGrad.addColorStop(0, 'rgba(6, 32, 14, 0.24)');
            depthGrad.addColorStop(0.65, 'rgba(18, 74, 32, 0.05)');
            depthGrad.addColorStop(1, 'rgba(8, 36, 15, 0.22)');
            cCtx.fillStyle = depthGrad;
            cCtx.fillRect(0, 0, size, size);

            // Base bump (neutral mid-gray) & natural satin roughness (not glossy plastic)
            bCtx.fillStyle = 'rgb(128, 128, 128)';
            bCtx.fillRect(0, 0, size, size);

            rCtx.fillStyle = 'rgb(138, 138, 138)';
            rCtx.fillRect(0, 0, size, size);

            // 2. Fine organic chlorophyll tissue variation
            for (let i = 0; i < 650; i++) {
                const x = Math.random() * size;
                const y = Math.random() * size;
                const rad = 2 + Math.random() * 11;
                const lighter = Math.random() > 0.52;
                cCtx.fillStyle = lighter ? 'rgba(72, 150, 62, 0.055)' : 'rgba(6, 30, 12, 0.07)';
                cCtx.beginPath();
                cCtx.arc(x, y, rad, 0, Math.PI * 2);
                cCtx.fill();

                rCtx.fillStyle = lighter ? 'rgba(122, 122, 122, 0.16)' : 'rgba(156, 156, 156, 0.16)';
                rCtx.beginPath();
                rCtx.arc(x, y, rad * 0.9, 0, Math.PI * 2);
                rCtx.fill();
            }

            // 3. Delicate tertiary reticulate venation (warm chlorophyll-green, subtle)
            cCtx.lineCap = 'round';
            bCtx.lineCap = 'round';
            for (let i = 0; i < 320; i++) {
                const x1 = size * 0.1 + Math.random() * size * 0.8;
                const y1 = size * 0.06 + Math.random() * size * 0.88;
                const angle = (Math.random() - 0.5) * 1.6 - Math.PI * 0.5;
                const len = 10 + Math.random() * 22;
                const x2 = x1 + Math.cos(angle) * len;
                const y2 = y1 + Math.sin(angle) * len;

                cCtx.strokeStyle = 'rgba(104, 172, 72, 0.10)';
                cCtx.lineWidth = 0.75;
                cCtx.beginPath();
                cCtx.moveTo(x1, y1);
                cCtx.lineTo(x2, y2);
                cCtx.stroke();

                bCtx.strokeStyle = 'rgba(116, 116, 116, 0.30)';
                bCtx.lineWidth = 0.8;
                bCtx.beginPath();
                bCtx.moveTo(x1, y1);
                bCtx.lineTo(x2, y2);
                bCtx.stroke();
            }

            // 4. Primary lateral veins with natural interveinal pillowing
            const pairCount = 9;
            for (let i = 0; i < pairCount; i++) {
                const t = 0.10 + (i / pairCount) * 0.78;
                const startY = size * (1 - t);
                const thick = 2.4 * (1 - t * 0.58);

                [-1, 1].forEach((side) => {
                    const offset = side === 1 ? 0 : 12;
                    const y0 = startY - offset;
                    const cpx = size * 0.5 + side * size * 0.22;
                    const cpy = y0 - size * 0.05;
                    const endX = size * 0.5 + side * size * 0.46;
                    const endY = y0 - size * 0.16;

                    // Soft dark shadow halo beside vein for subtle recessed channel
                    cCtx.strokeStyle = 'rgba(5, 24, 10, 0.22)';
                    cCtx.lineWidth = thick + 2.2;
                    cCtx.beginPath();
                    cCtx.moveTo(size * 0.5, y0);
                    cCtx.quadraticCurveTo(cpx, cpy, endX, endY);
                    cCtx.stroke();

                    // Warm organic leaf vein color (not chalky white)
                    cCtx.strokeStyle = tint.vein;
                    cCtx.lineWidth = thick;
                    cCtx.beginPath();
                    cCtx.moveTo(size * 0.5, y0);
                    cCtx.quadraticCurveTo(cpx, cpy, endX, endY);
                    cCtx.stroke();

                    // Subtle recessed vein groove in bump map
                    bCtx.strokeStyle = 'rgb(98, 98, 98)';
                    bCtx.lineWidth = thick + 1.8;
                    bCtx.beginPath();
                    bCtx.moveTo(size * 0.5, y0);
                    bCtx.quadraticCurveTo(cpx, cpy, endX, endY);
                    bCtx.stroke();

                    // Secondary branching veinlet
                    const bx0 = size * 0.5 + side * size * 0.21;
                    const by0 = y0 - size * 0.055;
                    cCtx.strokeStyle = 'rgba(112, 182, 76, 0.26)';
                    cCtx.lineWidth = Math.max(0.75, thick * 0.45);
                    cCtx.beginPath();
                    cCtx.moveTo(bx0, by0);
                    cCtx.quadraticCurveTo(bx0 + side * 38, by0 - 8, bx0 + side * 68, by0 - 42);
                    cCtx.stroke();
                });
            }

            // 5. Central midrib blend in texture
            const midGrad = cCtx.createLinearGradient(size * 0.5 - 6, 0, size * 0.5 + 6, 0);
            midGrad.addColorStop(0, 'rgba(116, 188, 78, 0)');
            midGrad.addColorStop(0.5, tint.midrib);
            midGrad.addColorStop(1, 'rgba(116, 188, 78, 0)');
            cCtx.fillStyle = midGrad;
            cCtx.fillRect(size * 0.5 - 6, 0, 12, size);

            const map = new THREE.CanvasTexture(colorCanvas);
            map.anisotropy = Math.min(8, renderer.capabilities.getMaxAnisotropy());
            const bumpMap = new THREE.CanvasTexture(bumpCanvas);
            const roughnessMap = new THREE.CanvasTexture(roughCanvas);

            return { map, bumpMap, roughnessMap };
        }

        // Smooth natural botanical silhouette (no jagged low-poly teeth)
        function leafHalfWidth(t) {
            const baseShape = Math.pow(Math.sin(Math.PI * Math.pow(t, 0.74)), 0.86);
            const tipTaper = 1.0 - 0.22 * Math.pow(t, 3.0);
            const gentleMargin = 1.0 + 0.012 * Math.sin(t * Math.PI * 10.0) * Math.sin(Math.PI * t);
            return 0.94 * baseShape * tipTaper * gentleMargin;
        }

        function evaluateLeafPoint(u, t, curveBend) {
            const y = -1.25 + t * 2.85;
            const halfW = leafHalfWidth(t);
            const x = u * halfW;

            const arch = Math.sin(t * Math.PI * 0.90) * curveBend - Math.pow(t, 2.3) * (curveBend * 0.58);
            const vFold = Math.abs(u) * 0.16 * Math.sin(Math.PI * t);
            const camber = -(u * u) * 0.09 * Math.sin(Math.PI * t);
            // Subtle organic wave along edges
            const organicWave = Math.sin(t * Math.PI * 7.0 + u * 1.4) * (u * u) * 0.020;
            const z = arch + vFold + camber + organicWave;

            return new THREE.Vector3(x, y, z);
        }

        function createRealisticLeaf(scale, tint, curveBend, withDewdrops) {
            const segU = 30;
            const segV = 56;
            const vertexCount = (segU + 1) * (segV + 1);
            const positions = new Float32Array(vertexCount * 3);
            const uvs = new Float32Array(vertexCount * 2);
            const indices = [];

            let ptr = 0;
            let uvPtr = 0;
            for (let j = 0; j <= segV; j++) {
                const t = j / segV;
                for (let i = 0; i <= segU; i++) {
                    const u = (i / segU) * 2 - 1;
                    const p = evaluateLeafPoint(u, t, curveBend);
                    positions[ptr++] = p.x * scale;
                    positions[ptr++] = p.y * scale;
                    positions[ptr++] = p.z * scale;

                    uvs[uvPtr++] = (u + 1) * 0.5;
                    uvs[uvPtr++] = t;
                }
            }

            for (let j = 0; j < segV; j++) {
                for (let i = 0; i < segU; i++) {
                    const a = j * (segU + 1) + i;
                    const b = a + 1;
                    const c = (j + 1) * (segU + 1) + i;
                    const d = c + 1;
                    indices.push(a, b, d);
                    indices.push(a, d, c);
                }
            }

            const geom = new THREE.BufferGeometry();
            geom.setAttribute('position', new THREE.BufferAttribute(positions, 3));
            geom.setAttribute('uv', new THREE.BufferAttribute(uvs, 2));
            geom.setIndex(indices);
            geom.computeVertexNormals();

            const textures = createLeafTextures(tint);
            const bladeMat = new THREE.MeshPhysicalMaterial({
                map: textures.map,
                bumpMap: textures.bumpMap,
                bumpScale: 0.026,
                roughnessMap: textures.roughnessMap,
                roughness: 0.64,
                metalness: 0.0,
                clearcoat: 0.14,
                clearcoatRoughness: 0.48,
                side: THREE.DoubleSide
            });

            const bladeMesh = new THREE.Mesh(geom, bladeMat);

            // Tapered 3D Petiole (Stem) + Midrib Spine
            const spinePoints = [];
            for (let k = 6; k >= 1; k--) {
                const pt = k / 6;
                const py = (-1.25 - pt * 0.46) * scale;
                const px = Math.sin(pt * 0.75) * 0.035 * scale;
                const pz = (-pt * 0.055) * scale;
                spinePoints.push(new THREE.Vector3(px, py, pz));
            }
            for (let j = 0; j <= 20; j++) {
                const t = (j / 20) * 0.94;
                const p = evaluateLeafPoint(0, t, curveBend);
                spinePoints.push(new THREE.Vector3(p.x * scale, p.y * scale, (p.z - 0.006) * scale));
            }

            const spineCurve = new THREE.CatmullRomCurve3(spinePoints);
            const spineGeom = new THREE.TubeGeometry(spineCurve, 40, 0.021 * scale, 10, false);
            const sPos = spineGeom.attributes.position;
            const radialSegments = 10;
            const tubularSegments = 40;
            for (let tIdx = 0; tIdx <= tubularSegments; tIdx++) {
                const frac = tIdx / tubularSegments;
                const center = spineCurve.getPointAt(frac);
                const radiusFactor = frac < 0.2
                    ? 1.40 - frac * 1.4
                    : Math.max(0.12, 1.10 * (1 - (frac - 0.2) / 0.85));
                for (let rIdx = 0; rIdx <= radialSegments; rIdx++) {
                    const idx = tIdx * (radialSegments + 1) + rIdx;
                    if (idx < sPos.count) {
                        sPos.setXYZ(
                            idx,
                            center.x + (sPos.getX(idx) - center.x) * radiusFactor,
                            center.y + (sPos.getY(idx) - center.y) * radiusFactor,
                            center.z + (sPos.getZ(idx) - center.z) * radiusFactor
                        );
                    }
                }
            }
            spineGeom.computeVertexNormals();

            const stemMat = new THREE.MeshStandardMaterial({
                color: tint.stemColor,
                roughness: 0.62,
                metalness: 0.0
            });
            const spineMesh = new THREE.Mesh(spineGeom, stemMat);

            const group = new THREE.Group();
            group.add(bladeMesh);
            group.add(spineMesh);

            // Crisp clear water droplets anchored on the leaf blade (single-pass glossy specular, no heavy transmission pass)
            if (withDewdrops) {
                const dewMat = new THREE.MeshPhysicalMaterial({
                    color: 0xdff8e6,
                    roughness: 0.06,
                    metalness: 0.05,
                    transparent: true,
                    opacity: 0.72,
                    clearcoat: 1.0,
                    clearcoatRoughness: 0.05
                });

                const droplets = [
                    { u: 0.34, t: 0.56, r: 0.048 },
                    { u: -0.40, t: 0.42, r: 0.034 },
                    { u: 0.20, t: 0.28, r: 0.025 }
                ];
                droplets.forEach((d) => {
                    const pt = evaluateLeafPoint(d.u, d.t, curveBend);
                    const drop = new THREE.Mesh(new THREE.SphereGeometry(d.r * scale, 20, 16), dewMat);
                    drop.scale.set(1.05, 1.12, 0.68);
                    drop.position.set(pt.x * scale, pt.y * scale, (pt.z + d.r * 0.42) * scale);
                    group.add(drop);
                });
            }

            return group;
        }

        // Build procedural botanical 3D leaf group
        const plantGroup = new THREE.Group();
        scene.add(plantGroup);

        // Deep saturated natural leaf palettes (no washed-out pastel mint)
        const mainTint = {
            base: '#0c3818',
            mid: '#155827',
            tip: '#1f7433',
            apex: '#348f41',
            vein: 'rgba(116, 186, 80, 0.46)',
            midrib: 'rgba(130, 198, 92, 0.72)',
            stemColor: 0x3b7a36
        };

        const leftTint = {
            base: '#092c13',
            mid: '#114720',
            tip: '#1a612c',
            apex: '#2b7a38',
            vein: 'rgba(98, 164, 68, 0.38)',
            midrib: 'rgba(112, 176, 80, 0.62)',
            stemColor: 0x2f642c
        };

        const rightTint = {
            base: '#10441d',
            mid: '#1b662d',
            tip: '#28823a',
            apex: '#449e4d',
            vein: 'rgba(128, 196, 90, 0.44)',
            midrib: 'rgba(140, 206, 100, 0.68)',
            stemColor: 0x45883e
        };

        // Primary hero leaf
        const mainLeaf = createRealisticLeaf(1.16, mainTint, 0.24, true);
        mainLeaf.rotation.set(0.20, -0.16, -0.10);
        plantGroup.add(mainLeaf);

        // Secondary flanking leaves for botanical depth
        const leftLeaf = createRealisticLeaf(0.75, leftTint, 0.18, false);
        leftLeaf.position.set(-0.90, -0.44, -0.44);
        leftLeaf.rotation.set(0.32, 0.36, 0.54);
        plantGroup.add(leftLeaf);

        const rightLeaf = createRealisticLeaf(0.68, rightTint, 0.16, false);
        rightLeaf.position.set(0.86, -0.56, -0.34);
        rightLeaf.rotation.set(0.28, -0.42, -0.60);
        plantGroup.add(rightLeaf);

        // Lightweight ambient floating botanical particles
        const particleCount = 46;
        const pPositions = new Float32Array(particleCount * 3);
        for (let i = 0; i < particleCount; i++) {
            pPositions[i * 3] = (Math.random() - 0.5) * 6.5;
            pPositions[i * 3 + 1] = (Math.random() - 0.5) * 4.8;
            pPositions[i * 3 + 2] = (Math.random() - 0.5) * 3.5 - 0.6;
        }
        const pGeom = new THREE.BufferGeometry();
        pGeom.setAttribute('position', new THREE.BufferAttribute(pPositions, 3));
        const pMat = new THREE.PointsMaterial({
            color: 0x6ec268,
            size: 0.052,
            transparent: true,
            opacity: 0.58
        });
        const particles = new THREE.Points(pGeom, pMat);
        scene.add(particles);

        // Mouse parallax (preserved exactly)
        let targetRotX = 0.08;
        let targetRotY = -0.12;
        const onPointerMove = (e) => {
            const rect = container.getBoundingClientRect();
            const nx = ((e.clientX - rect.left) / rect.width) * 2 - 1;
            const ny = ((e.clientY - rect.top) / rect.height) * 2 - 1;
            targetRotY = nx * 0.38;
            targetRotX = -ny * 0.22;
        };
        container.addEventListener('pointermove', onPointerMove, { passive: true });

        // Resize observer
        const onResize = () => {
            const w = container.clientWidth || 520;
            const h = container.clientHeight || 480;
            camera.aspect = w / h;
            camera.updateProjectionMatrix();
            renderer.setSize(w, h, false);
        };
        window.addEventListener('resize', onResize);

        let isInViewport = true;
        let rafId = null;
        if ('IntersectionObserver' in window) {
            const visObserver = new IntersectionObserver((entries) => {
                isInViewport = entries[0].isIntersecting;
                if (isInViewport && !reducedMotion && rafId === null) {
                    rafId = requestAnimationFrame(animate);
                }
            }, { threshold: 0.02 });
            visObserver.observe(container);
        }

        const clock = new THREE.Clock();
        function animate() {
            rafId = null;
            if (!isInViewport && !reducedMotion) {
                return;
            }
            const elapsed = clock.getElapsedTime();
            if (!reducedMotion) {
                plantGroup.rotation.y += (targetRotY + Math.sin(elapsed * 0.7) * 0.14 - plantGroup.rotation.y) * 0.06;
                plantGroup.rotation.x += (targetRotX + Math.cos(elapsed * 0.55) * 0.06 - plantGroup.rotation.x) * 0.06;
                plantGroup.position.y = Math.sin(elapsed * 1.1) * 0.09;
                particles.rotation.y = elapsed * 0.04;
            }
            renderer.render(scene, camera);
            if (!reducedMotion && isInViewport) {
                rafId = requestAnimationFrame(animate);
            }
        }
        animate();
    });
})();
