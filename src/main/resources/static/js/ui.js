/* Mejoras progresivas: los formularios y filtros del servidor funcionan sin JS. */
(() => {
    'use strict';

    const motion = window.matchMedia('(prefers-reduced-motion: no-preference)');
    const money = value => `S/ ${new Intl.NumberFormat('es-PE', {
        minimumFractionDigits: 2, maximumFractionDigits: 2
    }).format(value)}`;
    const normalize = text => text.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLocaleLowerCase('es');

    document.querySelectorAll('[data-client-control]').forEach(control => { control.hidden = false; });

    // Filtrar nunca elimina controles: las cantidades seleccionadas se conservan.
    document.querySelectorAll('[data-filter-input]').forEach(input => {
        const group = input.dataset.filterInput;
        const rows = [...document.querySelectorAll(`[data-filter-group="${group}"]`)];
        const status = document.querySelector(`[data-filter-status="${group}"]`);
        const filter = () => {
            const term = normalize(input.value.trim());
            rows.forEach(row => { row.hidden = !normalize(row.dataset.filterName).includes(term); });
            status.textContent = `${rows.filter(row => !row.hidden).length} de ${rows.length} artículos visibles`;
            document.dispatchEvent(new Event('ui:filter'));
        };
        input.addEventListener('input', filter);
        filter();
    });

    document.querySelectorAll('[data-packer]').forEach(form => {
        const rows = [...form.querySelectorAll('[data-packer-row]')];
        const submit = form.querySelector('[data-create-order]');
        const summary = form.querySelector('[data-packer-summary]');
        summary.hidden = false;
        const update = () => {
            let articles = 0, units = 0, cents = 0, hiddenSelection = false;
            rows.forEach(row => {
                const input = row.querySelector('[data-quantity]');
                const quantity = input.validity.valid ? Number(input.value) : 0;
                row.classList.toggle('is-selected', quantity > 0);
                row.querySelector('[data-step="-1"]').disabled = !quantity;
                row.querySelector('[data-step="1"]').disabled = quantity >= Number(input.max);
                if (quantity > 0) {
                    articles++;
                    units += quantity;
                    cents += Math.round(Number(row.dataset.precio) * 100) * quantity;
                    hiddenSelection ||= row.hidden;
                }
            });
            form.querySelector('[data-item-count]').textContent = articles;
            form.querySelector('[data-unit-count]').textContent = units;
            form.querySelector('[data-packer-total]').textContent = money(cents / 100);
            form.querySelector('[data-hidden-selection]').hidden = !hiddenSelection;
            form.querySelector('.packer-summary').classList.toggle('has-selection', articles > 0);
            submit.disabled = articles === 0;
        };
        rows.forEach(row => {
            const input = row.querySelector('[data-quantity]');
            row.querySelectorAll('[data-step]').forEach(button => {
                button.hidden = false;
                button.addEventListener('click', () => {
                    const current = Number(input.value) || 0;
                    input.value = Math.max(Number(input.min), Math.min(Number(input.max),
                        Math.trunc(current) + Number(button.dataset.step)));
                    update();
                });
            });
            input.addEventListener('input', update);
            input.addEventListener('change', () => {
                if (input.value !== '' && Number.isFinite(Number(input.value))) {
                    input.value = Math.max(Number(input.min), Math.min(Number(input.max), Math.trunc(Number(input.value))));
                }
                update();
            });
        });
        form.addEventListener('submit', event => {
            if (submit.disabled) event.preventDefault();
        });
        document.addEventListener('ui:filter', update);
        window.addEventListener('pageshow', update);
        update();
    });

    const productForm = document.querySelector('[data-product-form]');
    if (productForm) {
        const preview = () => {
            document.querySelector('[data-preview-name]').textContent = productForm.elements.nombre.value.trim() || 'Nombre del producto';
            document.querySelector('[data-preview-type]').textContent = productForm.elements.tipo.value.trim() || 'Tipo de producto';
            document.querySelector('[data-preview-price]').textContent = money(Math.max(0, Number(productForm.elements.precio.value) || 0));
        };
        productForm.addEventListener('input', preview);
        preview();
    }

    document.querySelectorAll('[data-movement-kind]').forEach(select => {
        const quantity = select.form.querySelector('[data-movement-quantity]');
        const update = () => { quantity.min = select.value === 'AJUSTE' ? '0' : '1'; };
        select.addEventListener('change', update);
        update();
    });

    document.querySelectorAll('[data-location-editor]').forEach(details => {
        const cancel = details.querySelector('[data-location-cancel]');
        const summary = details.querySelector('summary');
        cancel.hidden = false;
        cancel.addEventListener('click', () => {
            details.querySelector('form').reset();
            details.open = false;
            summary.focus();
        });
        details.addEventListener('toggle', () => {
            if (details.open && motion.matches) {
                details.querySelector('form').animate(
                    [{ opacity: 0, transform: 'translateY(-8px)' }, { opacity: 1, transform: 'translateY(0)' }],
                    { duration: 220, easing: 'cubic-bezier(0.23, 1, 0.32, 1)' }
                );
            }
        });
    });

    document.querySelectorAll('[data-nav-toggle]').forEach(toggle => {
        const header = toggle.closest('header');
        const nav = document.getElementById(toggle.getAttribute('aria-controls'));
        const mobile = window.matchMedia('(max-width: 820px)');
        header.classList.add('nav-enhanced');
        const setOpen = open => {
            header.classList.toggle('is-nav-open', open);
            toggle.setAttribute('aria-expanded', String(open));
        };
        const resize = () => { toggle.hidden = !mobile.matches; setOpen(!mobile.matches); };
        toggle.addEventListener('click', () => setOpen(toggle.getAttribute('aria-expanded') !== 'true'));
        nav.addEventListener('keydown', event => {
            if (event.key === 'Escape' && mobile.matches) { setOpen(false); toggle.focus(); }
        });
        mobile.addEventListener('change', resize);
        resize();
    });

    document.querySelectorAll('.message-success, .message-error').forEach(message => {
        const close = document.createElement('button');
        close.type = 'button';
        close.className = 'message-close';
        close.setAttribute('aria-label', 'Cerrar mensaje');
        close.textContent = '×';
        message.classList.add('dismissible-message');
        message.append(close);
        let timer;
        const dismiss = () => {
            window.clearTimeout(timer);
            if (message.contains(document.activeElement)) document.querySelector('main')?.focus();
            message.classList.add('is-dismissing');
            window.setTimeout(() => message.remove(), motion.matches ? 220 : 0);
        };
        const schedule = () => {
            window.clearTimeout(timer);
            if (message.classList.contains('message-success')) {
                timer = window.setTimeout(() => {
                    if (!message.matches(':hover') && !message.contains(document.activeElement)) dismiss();
                }, 5000);
            }
        };
        close.addEventListener('click', dismiss);
        message.addEventListener('mouseenter', () => window.clearTimeout(timer));
        message.addEventListener('focusin', () => window.clearTimeout(timer));
        message.addEventListener('mouseleave', schedule);
        message.addEventListener('focusout', schedule);
        schedule();
    });

    // El navegador valida primero. No se deshabilitan campos que deban enviarse.
    document.querySelectorAll('form[method="post"]').forEach(form => {
        form.addEventListener('submit', event => {
            if (event.defaultPrevented) return;
            if (form.dataset.submitting) { event.preventDefault(); return; }
            form.dataset.submitting = 'true';
            form.setAttribute('aria-busy', 'true');
            const button = event.submitter || form.querySelector('button[type="submit"]');
            if (button) {
                button.dataset.originalText = button.textContent;
                button.textContent = 'Guardando…';
                button.setAttribute('aria-busy', 'true');
                button.setAttribute('aria-disabled', 'true');
            }
        });
    });
    window.addEventListener('pageshow', () => {
        document.querySelectorAll('form[data-submitting]').forEach(form => {
            delete form.dataset.submitting;
            form.removeAttribute('aria-busy');
            form.querySelectorAll('[data-original-text]').forEach(button => {
                button.textContent = button.dataset.originalText;
                delete button.dataset.originalText;
                button.removeAttribute('aria-busy');
                button.removeAttribute('aria-disabled');
            });
        });
    });

    if (motion.matches) {
        document.querySelectorAll('.ops-product-grid, .ops-kpis, .ops-table tbody').forEach(group => {
            [...group.children].slice(0, 8).forEach((item, index) => {
                // Solapamiento corto: el último elemento aparece a los 90 ms.
                item.animate([{ opacity: 0, transform: 'translateY(8px)' }, { opacity: 1, transform: 'translateY(0)' }],
                    { duration: 200, delay: [0, 40, 70, 90][Math.min(index, 3)], easing: 'cubic-bezier(0.23, 1, 0.32, 1)', fill: 'backwards' });
            });
        });
        document.querySelectorAll('[data-count]').forEach(element => {
            const value = Number(element.dataset.count);
            if (!Number.isFinite(value)) return;
            const finalText = element.textContent;
            const start = performance.now();
            const count = now => {
                if (!motion.matches) { element.textContent = finalText; return; }
                const progress = Math.min((now - start) / 250, 1);
                const current = value * (1 - (1 - progress) ** 3);
                element.textContent = element.hasAttribute('data-count-currency') ? money(current) : Math.round(current).toLocaleString('es-PE');
                if (progress < 1) window.requestAnimationFrame(count);
                else element.textContent = finalText;
            };
            window.requestAnimationFrame(count);
        });
    }
})();
