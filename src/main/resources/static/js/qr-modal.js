(() => {
    const dialog = document.querySelector("[data-qr-result-dialog]");
    if (!dialog) return;

    const closeButton = dialog.querySelector("[data-dialog-close]");
    closeButton?.addEventListener("click", () => dialog.close());
    dialog.addEventListener("click", (event) => {
        if (event.target === dialog) dialog.close();
    });

    if (typeof dialog.showModal === "function") {
        dialog.showModal();
    } else {
        dialog.setAttribute("open", "");
        dialog.classList.add("qr-result-dialog-fallback");
    }
})();
