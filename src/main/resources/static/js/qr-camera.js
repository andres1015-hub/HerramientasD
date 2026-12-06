(() => {
    const dialog = document.querySelector("[data-qr-camera-dialog]");
    const openButton = document.querySelector("[data-open-qr-scanner]");
    const closeButton = dialog?.querySelector("[data-close-qr-camera]");
    const video = dialog?.querySelector("[data-qr-camera-video]");
    const reader = dialog?.querySelector("[data-qr-camera-reader]");
    const status = dialog?.querySelector("[data-qr-camera-status]");
    if (!dialog || !openButton || !video || !status) return;

    const LIBRERIA_RESPALDO = document.currentScript?.src
        ? new URL("html5-qrcode.min.js", document.currentScript.src).href
        : "/js/html5-qrcode.min.js";

    let stream;
    let detector;
    let frame;
    let scanning = false;
    let respaldo;          // instancia de Html5Qrcode cuando no hay BarcodeDetector
    let cargaLibreria;     // promesa de carga de html5-qrcode (una sola vez)

    function mostrarVideoNativo(visible) {
        video.hidden = !visible;
        if (reader) reader.hidden = visible;
    }

    function stopCamera() {
        scanning = false;
        if (frame) cancelAnimationFrame(frame);
        stream?.getTracks().forEach((track) => track.stop());
        stream = undefined;
        video.srcObject = null;
        if (respaldo) {
            const instancia = respaldo;
            respaldo = undefined;
            instancia.stop().catch(() => {}).finally(() => {
                try { instancia.clear(); } catch { /* ya limpio */ }
            });
        }
    }

    function openScannedOrder(value) {
        let destination;
        try {
            destination = new URL(value, window.location.href);
        } catch {
            status.textContent = "El código leído no contiene un enlace válido.";
            return false;
        }

        // Se aceptan QR antiguos (ruta relativa) y nuevos (URL completa de APP_URL_PUBLICA),
        // aunque se haya entrado por otra dirección (www, IP, localhost). Solo se usa el número
        // de pedido: la navegación queda siempre dentro de esta misma aplicación.
        const detalle = destination.searchParams.get("detalle") || "";
        if (!/^(https?:)$/.test(destination.protocol)
            || !/\/operaciones\/paquetes\/?$/.test(destination.pathname)
            || !/^\d{1,18}$/.test(detalle)) {
            status.textContent = "Este QR no corresponde a un pedido de esta aplicación.";
            return false;
        }

        stopCamera();
        const interno = new URL("/operaciones/paquetes", window.location.origin);
        interno.searchParams.set("detalle", detalle);
        // Abre la ventana de "confirmar recepción": escanear nunca marca el pedido por sí solo.
        interno.searchParams.set("recepcion", "1");
        window.location.assign(interno.href);
        return true;
    }

    // ---- Lector nativo (BarcodeDetector: Chrome/Edge en Android, macOS y ChromeOS) ----

    async function detectorNativoDisponible() {
        if (!("BarcodeDetector" in window)) return false;
        try {
            const formatos = await window.BarcodeDetector.getSupportedFormats();
            return formatos.includes("qr_code");
        } catch {
            return false;
        }
    }

    async function scanFrame() {
        if (!scanning || video.readyState < HTMLMediaElement.HAVE_CURRENT_DATA) {
            if (scanning) frame = requestAnimationFrame(scanFrame);
            return;
        }

        try {
            const codes = await detector.detect(video);
            const value = codes.find((code) => code.rawValue)?.rawValue;
            if (value && openScannedOrder(value)) return;
        } catch {
            status.textContent = "No se pudo leer el QR. Mantén el código dentro del encuadre.";
        }

        if (scanning) frame = requestAnimationFrame(scanFrame);
    }

    async function iniciarNativo() {
        mostrarVideoNativo(true);
        detector = new window.BarcodeDetector({ formats: ["qr_code"] });
        stream = await navigator.mediaDevices.getUserMedia({
            audio: false,
            video: { facingMode: { ideal: "environment" } }
        });
        if (!dialog.open) {
            stopCamera();
            return;
        }
        video.srcObject = stream;
        await video.play();
        status.textContent = "Apunta la cámara al código QR del pedido.";
        scanning = true;
        frame = requestAnimationFrame(scanFrame);
    }

    // ---- Respaldo con html5-qrcode (Firefox, Safari, Chrome/Edge en Windows y Linux) ----

    function cargarLibreria() {
        if (window.__Html5QrcodeLibrary__?.Html5Qrcode) return Promise.resolve();
        if (!cargaLibreria) {
            cargaLibreria = new Promise((resolve, reject) => {
                const script = document.createElement("script");
                script.src = LIBRERIA_RESPALDO;
                script.async = true;
                script.onload = () => resolve();
                script.onerror = () => {
                    cargaLibreria = undefined;
                    reject(new Error("No se pudo cargar el lector QR"));
                };
                document.head.appendChild(script);
            });
        }
        return cargaLibreria;
    }

    async function iniciarRespaldo() {
        if (!reader) {
            throw new Error("Falta el contenedor del lector QR");
        }
        mostrarVideoNativo(false);
        status.textContent = "Cargando lector de códigos QR…";
        await cargarLibreria();
        if (!dialog.open) return;

        const { Html5Qrcode } = window.__Html5QrcodeLibrary__;
        respaldo = new Html5Qrcode(reader.id, { verbose: false });
        await respaldo.start(
            { facingMode: "environment" },
            { fps: 10, qrbox: (ancho, alto) => {
                const lado = Math.floor(Math.min(ancho, alto) * 0.7);
                return { width: lado, height: lado };
            } },
            (texto) => { openScannedOrder(texto); },
            () => { /* fotograma sin QR: se sigue intentando */ }
        );
        if (!dialog.open) {
            stopCamera();
            return;
        }
        status.textContent = "Apunta la cámara al código QR del pedido.";
    }

    // ---- Arranque ----

    async function startCamera() {
        if (!window.isSecureContext || !navigator.mediaDevices?.getUserMedia) {
            status.textContent = "La cámara solo funciona con HTTPS o desde localhost. "
                + "Pide al administrador que publique la aplicación con HTTPS.";
            return;
        }

        try {
            if (await detectorNativoDisponible()) {
                await iniciarNativo();
            } else {
                await iniciarRespaldo();
            }
        } catch (error) {
            stopCamera();
            const nombre = error?.name || "";
            const texto = String(error?.message || error || "");
            if (nombre === "NotAllowedError" || /permission|NotAllowed/i.test(texto)) {
                status.textContent = "Permite el acceso a la cámara para escanear el pedido.";
            } else if (nombre === "NotFoundError" || /NotFound|no camera/i.test(texto)) {
                status.textContent = "No se encontró ninguna cámara en este dispositivo.";
            } else if (/cargar el lector/.test(texto)) {
                status.textContent = "No se pudo cargar el lector QR. Revisa la conexión e inténtalo de nuevo.";
            } else {
                status.textContent = "No se pudo iniciar la cámara. Comprueba que esté disponible e inténtalo de nuevo.";
            }
        }
    }

    openButton.addEventListener("click", () => {
        if (!dialog.open) dialog.showModal();
        status.textContent = "Preparando cámara…";
        startCamera();
    });
    closeButton?.addEventListener("click", () => dialog.close());
    dialog.addEventListener("click", (event) => {
        if (event.target === dialog) dialog.close();
    });
    dialog.addEventListener("close", stopCamera);
    window.addEventListener("pagehide", stopCamera);
})();
