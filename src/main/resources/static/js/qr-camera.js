(() => {
    const dialog = document.querySelector("[data-qr-camera-dialog]");
    const openButton = document.querySelector("[data-open-qr-scanner]");
    const closeButton = dialog?.querySelector("[data-close-qr-camera]");
    const video = dialog?.querySelector("[data-qr-camera-video]");
    const status = dialog?.querySelector("[data-qr-camera-status]");
    if (!dialog || !openButton || !video || !status) return;

    let stream;
    let detector;
    let frame;
    let scanning = false;

    function stopCamera() {
        scanning = false;
        if (frame) cancelAnimationFrame(frame);
        stream?.getTracks().forEach((track) => track.stop());
        stream = undefined;
        video.srcObject = null;
    }

    function openScannedOrder(value) {
        let destination;
        try {
            destination = new URL(value, window.location.href);
        } catch {
            status.textContent = "El codigo leido no contiene un enlace valido.";
            return false;
        }

        if (destination.origin !== window.location.origin
            || destination.pathname !== "/operaciones/paquetes"
            || !/^\d+$/.test(destination.searchParams.get("detalle") || "")) {
            status.textContent = "Este QR no corresponde a un pedido de esta aplicacion.";
            return false;
        }

        stopCamera();
        window.location.assign(destination.href);
        return true;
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
            status.textContent = "No se pudo leer el QR. Manten el codigo dentro del encuadre.";
        }

        if (scanning) frame = requestAnimationFrame(scanFrame);
    }

    async function startCamera() {
        if (!("BarcodeDetector" in window)) {
            status.textContent = "Este navegador no permite leer QR con la camara. Prueba con Chrome o Edge actualizado.";
            return;
        }
        if (!navigator.mediaDevices?.getUserMedia) {
            status.textContent = "La camara requiere una conexion segura (HTTPS) o localhost.";
            return;
        }

        try {
            const supported = await window.BarcodeDetector.getSupportedFormats();
            if (!supported.includes("qr_code")) {
                status.textContent = "Este navegador no admite lectura de codigos QR.";
                return;
            }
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
            status.textContent = "Apunta la camara al codigo QR del pedido.";
            scanning = true;
            frame = requestAnimationFrame(scanFrame);
        } catch (error) {
            stopCamera();
            status.textContent = error?.name === "NotAllowedError"
                ? "Permite el acceso a la camara para escanear el pedido."
                : "No se pudo iniciar la camara. Comprueba que este disponible e intentalo de nuevo.";
        }
    }

    openButton.addEventListener("click", () => {
        if (!dialog.open) dialog.showModal();
        startCamera();
    });
    closeButton?.addEventListener("click", () => dialog.close());
    dialog.addEventListener("click", (event) => {
        if (event.target === dialog) dialog.close();
    });
    dialog.addEventListener("close", stopCamera);
    window.addEventListener("pagehide", stopCamera);
})();
