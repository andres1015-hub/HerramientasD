(function () {
  var startBtn = document.getElementById('qr-camera-start');
  var stopBtn = document.getElementById('qr-camera-stop');
  var readerEl = document.getElementById('qr-camera-reader');
  var statusEl = document.getElementById('qr-camera-status');
  if (!startBtn || !readerEl || !statusEl || typeof Html5Qrcode === 'undefined') return;

  var scanner = null;
  var running = false;

  function setStatus(msg, isError) {
    statusEl.textContent = msg;
    statusEl.className = 'field-help' + (isError ? ' message message-error' : '');
  }

  function stopCamera() {
    if (!scanner || !running) {
      startBtn.hidden = false;
      stopBtn.hidden = true;
      return;
    }
    scanner.stop().then(function () {
      running = false;
      startBtn.hidden = false;
      stopBtn.hidden = true;
      setStatus('Cámara detenida.');
    }).catch(function () {
      running = false;
      startBtn.hidden = false;
      stopBtn.hidden = true;
      setStatus('Cámara detenida.');
    });
  }

  function onScan(decodedText) {
    if (!decodedText) return;
    var value = String(decodedText).trim();
    if (!value) return;
    stopCamera();
    setStatus('Código detectado. Consultando...');
    window.location.href = '/operaciones/qr?codigo=' + encodeURIComponent(value);
  }

  startBtn.addEventListener('click', function () {
    if (running) return;
    if (!window.isSecureContext) {
      setStatus('La cámara requiere HTTPS o localhost.', true);
      return;
    }
    startBtn.hidden = true;
    stopBtn.hidden = false;
    setStatus('Solicitando acceso a la cámara...');
    scanner = new Html5Qrcode('qr-camera-reader');
    var config = { fps: 10, qrbox: function (w, h) {
      var size = Math.floor(Math.min(w, h) * 0.7);
      size = Math.max(180, Math.min(size, 320));
      return { width: size, height: size };
    } };
    scanner.start({ facingMode: 'environment' }, config, onScan, function () {})
      .then(function () {
        running = true;
        setStatus('Cámara activa. Apunta al código QR.');
      })
      .catch(function (err) {
        running = false;
        startBtn.hidden = false;
        stopBtn.hidden = true;
        var msg = 'No se pudo acceder a la cámara.';
        var name = err && err.name ? err.name : '';
        if (name === 'NotAllowedError') msg = 'Permiso de cámara denegado. Habilítalo en el navegador.';
        else if (name === 'NotFoundError') msg = 'No se encontró una cámara disponible.';
        else if (name === 'NotReadableError') msg = 'La cámara está en uso por otra aplicación.';
        setStatus(msg, true);
      });
  });

  stopBtn.addEventListener('click', stopCamera);
  window.addEventListener('beforeunload', function () { if (running && scanner) { scanner.stop().catch(function () {}); } });
})();
