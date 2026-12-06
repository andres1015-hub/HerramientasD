// Ventana "confirmar recepción" que se abre al llegar desde el QR de un pedido.
(() => {
    const dialog = document.querySelector("[data-recepcion-dialog]");
    if (!dialog) return;

    // Sin JavaScript el diálogo ya se ve (atributo open); con JavaScript pasa a ser modal.
    if (typeof dialog.showModal === "function") {
        if (dialog.open) dialog.close();
        dialog.showModal();
    }

    dialog.querySelectorAll("[data-close-recepcion]").forEach((boton) =>
        boton.addEventListener("click", () => dialog.close()));
    dialog.addEventListener("click", (event) => {
        if (event.target === dialog) dialog.close();
    });

    // Al cerrar, se quita "recepcion" de la URL para que recargar no vuelva a abrir la ventana.
    dialog.addEventListener("close", () => {
        const url = new URL(window.location.href);
        if (url.searchParams.has("recepcion")) {
            url.searchParams.delete("recepcion");
            window.history.replaceState(null, "", url.pathname + url.search + url.hash);
        }
    });
})();
