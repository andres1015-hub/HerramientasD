/* Mejoras progresivas de interfaz. Las vistas y formularios funcionan sin este archivo. */
(() => {
    'use strict';

    const root = document.documentElement;
    const motion = window.matchMedia('(prefers-reduced-motion: no-preference)');
    const darkPreference = window.matchMedia('(prefers-color-scheme: dark)');
    const money = value => 'S/ ' + new Intl.NumberFormat('es-PE', { minimumFractionDigits: 2, maximumFractionDigits: 2 }).format(value);
    const normalize = text => (text || '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLocaleLowerCase('es');
    const safeStore = (method, key, value) => { try { if (method === 'get') return localStorage.getItem(key); localStorage.setItem(key, value); } catch (_) { return null; } };

    root.classList.add('js-anim');
    const savedTheme = safeStore('get', 'herramientasd-theme');
    const applyTheme = theme => {
        root.dataset.theme = theme;
        const toggle = document.querySelector('[data-theme-toggle]');
        if (toggle) {
            const dark = theme === 'dark';
            toggle.setAttribute('aria-pressed', String(dark));
            toggle.setAttribute('aria-label', dark ? 'Activar modo claro' : 'Activar modo oscuro');
        }
    };
    applyTheme(savedTheme || (darkPreference.matches ? 'dark' : 'light'));
    document.querySelector('[data-theme-toggle]')?.addEventListener('click', () => {
        const next = root.dataset.theme === 'dark' ? 'light' : 'dark';
        safeStore('set', 'herramientasd-theme', next);
        applyTheme(next);
    });
    if (!savedTheme) darkPreference.addEventListener('change', event => applyTheme(event.matches ? 'dark' : 'light'));

    const dateLabel = document.querySelector('[data-current-date]');
    if (dateLabel) dateLabel.textContent = new Intl.DateTimeFormat('es-PE', { weekday: 'long', day: 'numeric', month: 'long' }).format(new Date());

    const sidebar = document.getElementById('sidebar');
    const navToggle = document.querySelector('[data-nav-toggle]');
    const overlay = document.querySelector('[data-nav-overlay]');
    if (sidebar && navToggle) {
        const setDrawer = open => {
            document.body.classList.toggle('nav-open', open);
            navToggle.setAttribute('aria-expanded', String(open));
            navToggle.setAttribute('aria-label', open ? 'Cerrar menú' : 'Abrir menú');
            if (overlay) overlay.hidden = !open;
        };
        navToggle.addEventListener('click', () => setDrawer(navToggle.getAttribute('aria-expanded') !== 'true'));
        overlay?.addEventListener('click', () => { setDrawer(false); navToggle.focus(); });
        sidebar.addEventListener('click', event => {
            if (event.target.closest('a')) setDrawer(false);
        });
        document.addEventListener('keydown', event => {
            if (event.key === 'Escape' && document.body.classList.contains('nav-open')) { setDrawer(false); navToggle.focus(); }
        });
        const desktop = window.matchMedia('(min-width: 1024px)');
        desktop.addEventListener('change', event => { if (event.matches) setDrawer(false); });
    }

    document.querySelectorAll('[aria-label]').forEach(element => {
        if (element.matches('.icon-button, .catalog-view-toggle button, [data-icon-action]')) element.dataset.tooltip = element.getAttribute('aria-label');
    });

    // Filtro local progresivo: Enter conserva el envío GET del formulario al servidor.
    document.querySelectorAll('[data-client-control]').forEach(control => { control.hidden = false; });
    document.querySelectorAll('[data-filter-input]').forEach(input => {
        const group = input.dataset.filterInput;
        const rows = Array.from(document.querySelectorAll('[data-filter-group="' + group + '"]'));
        const status = document.querySelector('[data-filter-status="' + group + '"]');
        const filter = () => {
            const term = normalize(input.value.trim());
            rows.forEach(row => { row.hidden = !normalize(row.dataset.filterName).includes(term); });
            if (status) status.textContent = rows.filter(row => !row.hidden).length + ' de ' + rows.length + ' artículos visibles';
            document.dispatchEvent(new Event('ui:filter'));
        };
        input.addEventListener('input', filter);
        filter();
    });

    // Filtros y vista de cuadrícula/lista del catálogo.
    const catalogGrid = document.querySelector('[data-catalog-grid]');
    const catalogViewButtons = Array.from(document.querySelectorAll('[data-catalog-view]'));
    if (catalogGrid && catalogViewButtons.length) {
        const setView = view => {
            catalogGrid.classList.toggle('is-list', view === 'list');
            catalogViewButtons.forEach(button => button.setAttribute('aria-pressed', String(button.dataset.catalogView === view)));
            safeStore('set', 'herramientasd-catalog-view', view);
        };
        setView(safeStore('get', 'herramientasd-catalog-view') || 'grid');
        catalogViewButtons.forEach(button => button.addEventListener('click', () => setView(button.dataset.catalogView)));
    }

    const typeColors = [
        ['#e3f1e8', '#1f513e'], ['#e6effa', '#285779'], ['#f5ecdd', '#805b26'],
        ['#efe9fb', '#5b479d'], ['#fbe9e5', '#984639'], ['#e4f1f1', '#286765']
    ];
    const applyTypeColor = (element, value) => {
        const text = normalize(value);
        let hash = 0;
        for (let i = 0; i < text.length; i++) hash = (hash * 31 + text.charCodeAt(i)) | 0;
        const pair = typeColors[Math.abs(hash) % typeColors.length];
        element.style.setProperty('--product-tint', pair[0]);
        element.style.setProperty('--product-ink', pair[1]);
    };
    document.querySelectorAll('[data-product-card]').forEach(card => {
        const name = card.dataset.productName || '';
        const type = card.dataset.productType || '';
        card.querySelector('[data-product-initial]')?.replaceChildren(document.createTextNode(name.trim().slice(0, 1) || 'P'));
        applyTypeColor(card, type);
        const stock = Number(card.dataset.stock || 0);
        const minimum = Number(card.dataset.stockMinimum || 0);
        const max = Math.max(stock, minimum * 3, 1);
        const bar = card.querySelector('[data-stock-bar]');
        if (bar) {
            bar.style.setProperty('--stock-width', Math.min(stock / max * 100, 100) + '%');
            bar.style.setProperty('--stock-color', stock === 0 ? 'var(--accent-coral)' : stock <= minimum ? 'var(--accent-amber)' : 'var(--brand-500)');
        }
    });

    document.querySelectorAll('[data-catalog-filter]').forEach(toggle => {
        toggle.addEventListener('change', () => {
            if (toggle.form) toggle.form.requestSubmit();
        });
    });

    const productForm = document.querySelector('[data-product-form]');
    if (productForm) {
        const previewCard = document.querySelector('[data-product-preview]');
        const updatePreview = () => {
            const name = productForm.elements.nombre.value.trim() || 'Nombre del producto';
            const type = productForm.elements.tipo.value.trim() || 'Tipo de producto';
            const price = Math.max(0, Number(productForm.elements.precio.value) || 0);
            const stockField = productForm.elements.stock;
            const stock = stockField ? Math.max(0, Number(stockField.value) || 0) : Number(previewCard?.dataset.stock || 0);
            document.querySelector('[data-preview-name]')?.replaceChildren(document.createTextNode(name));
            document.querySelector('[data-preview-initial]')?.replaceChildren(document.createTextNode(name.slice(0, 1)));
            document.querySelector('[data-preview-type]')?.replaceChildren(document.createTextNode(type));
            document.querySelector('[data-preview-price]')?.replaceChildren(document.createTextNode(money(price)));
            const stockText = document.querySelector('[data-preview-stock]');
            if (stockText) stockText.textContent = stock + ' unidades disponibles';
            if (previewCard) {
                applyTypeColor(previewCard, type);
                const bar = previewCard.querySelector('[data-preview-bar]');
                const minimum = Number(productForm.elements.stockMinimo?.value || 0);
                const max = Math.max(stock, minimum * 3, 1);
                if (bar) {
                    bar.style.setProperty('--stock-width', Math.min(stock / max * 100, 100) + '%');
                    bar.style.setProperty('--stock-color', stock === 0 ? 'var(--accent-coral)' : stock <= minimum ? 'var(--accent-amber)' : 'var(--brand-500)');
                }
            }
        };
        productForm.addEventListener('input', updatePreview);
        updatePreview();
    }

    document.querySelectorAll('[data-movement-kind]').forEach(select => {
        const quantity = select.form?.querySelector('[data-movement-quantity]');
        if (!quantity) return;
        const update = () => { quantity.min = select.value === 'AJUSTE' ? '0' : '1'; };
        select.addEventListener('change', update);
        update();
    });

    document.querySelectorAll('[data-location-editor]').forEach(details => {
        const cancel = details.querySelector('[data-location-cancel]');
        const summary = details.querySelector('summary');
        if (!cancel || !summary) return;
        cancel.hidden = false;
        cancel.addEventListener('click', () => {
            details.querySelector('form')?.reset();
            details.open = false;
            summary.focus();
        });
        details.addEventListener('toggle', () => {
            if (details.open && motion.matches) details.querySelector('form')?.animate(
                [{ opacity: 0, transform: 'translateY(-8px)' }, { opacity: 1, transform: 'translateY(0)' }],
                { duration: 220, easing: 'cubic-bezier(.23,1,.32,1)', fill: 'both' });
        });
    });

    // Pestañas del QR. Si JavaScript no carga, los tres formularios quedan visibles.
    document.querySelectorAll('[data-tabs]').forEach(tabs => {
        const buttons = Array.from(tabs.querySelectorAll('[data-tab-target]'));
        const panels = Array.from(document.querySelectorAll('[data-tab-panel]'));
        if (!buttons.length || !panels.length) return;
        tabs.hidden = false;
        const activate = (name, focus) => {
            buttons.forEach(button => {
                const active = button.dataset.tabTarget === name;
                button.setAttribute('aria-selected', String(active));
                button.tabIndex = active ? 0 : -1;
                if (focus && active) button.focus();
            });
            panels.forEach(panel => { panel.hidden = panel.dataset.tabPanel !== name; });
        };
        buttons.forEach((button, index) => {
            button.addEventListener('click', () => activate(button.dataset.tabTarget, false));
            button.addEventListener('keydown', event => {
                if (!['ArrowLeft', 'ArrowRight', 'Home', 'End'].includes(event.key)) return;
                event.preventDefault();
                const next = event.key === 'Home' ? 0 : event.key === 'End' ? buttons.length - 1 :
                    (index + (event.key === 'ArrowRight' ? 1 : buttons.length - 1)) % buttons.length;
                activate(buttons[next].dataset.tabTarget, true);
            });
        });
        activate(buttons[0].dataset.tabTarget, false);
    });

    document.querySelectorAll('[data-password-toggle]').forEach(button => {
        const input = document.getElementById(button.getAttribute('aria-controls'));
        if (!input) return;
        button.addEventListener('click', () => {
            const visible = input.type === 'password';
            input.type = visible ? 'text' : 'password';
            button.setAttribute('aria-pressed', String(visible));
            button.setAttribute('aria-label', visible ? 'Ocultar contraseña' : 'Mostrar contraseña');
            button.textContent = visible ? 'Ocultar' : 'Mostrar';
        });
    });
    document.querySelectorAll('[data-dni-counter]').forEach(input => {
        const counter = document.getElementById(input.dataset.dniCounter);
        const update = () => { if (counter) counter.textContent = input.value.length + '/8'; };
        input.addEventListener('input', update);
        update();
    });

    document.querySelectorAll('[data-password-strength]').forEach(input => {
        const meter = document.getElementById(input.dataset.passwordStrength);
        const update = () => {
            if (!meter) return;
            const value = input.value;
            const strength = !value ? 0 : Math.min(4, (value.length >= 8 ? 1 : 0) + (/[A-Z]/.test(value) ? 1 : 0) + (/[0-9]/.test(value) ? 1 : 0) + (/[^A-Za-z0-9]/.test(value) ? 1 : 0));
            meter.dataset.strength = String(strength);
            meter.style.setProperty('--strength-color', strength <= 1 ? 'var(--accent-coral)' : strength <= 2 ? 'var(--accent-amber)' : 'var(--brand-500)');
            meter.setAttribute('aria-label', ['Sin contraseña', 'Débil', 'Aceptable', 'Buena', 'Fuerte'][strength]);
        };
        input.addEventListener('input', update);
        update();
    });

    document.querySelectorAll('[data-packer]').forEach(form => {
        const rows = Array.from(form.querySelectorAll('[data-packer-row]'));
        const submit = form.querySelector('[data-create-order]');
        const summary = form.querySelector('[data-packer-summary]');
        if (!submit || !summary) return;
        summary.hidden = false;
        const update = () => {
            let articles = 0, units = 0, cents = 0, hiddenSelection = false;
            const lines = [];
            rows.forEach(row => {
                const input = row.querySelector('[data-quantity]');
                const quantity = input && input.validity.valid ? Number(input.value) : 0;
                row.classList.toggle('is-selected', quantity > 0);
                const minus = row.querySelector('[data-step="-1"]');
                const plus = row.querySelector('[data-step="1"]');
                if (minus) minus.disabled = !quantity;
                if (plus) plus.disabled = !input || quantity >= Number(input.max);
                if (quantity > 0) {
                    articles++;
                    units += quantity;
                    const priceCents = Math.round(Number(row.dataset.precio) * 100);
                    cents += priceCents * quantity;
                    hiddenSelection ||= row.hidden;
                    lines.push({ name: row.dataset.productName || row.querySelector('[data-label="Producto"]')?.textContent || 'Producto', quantity, subtotal: money(priceCents * quantity / 100) });
                }
            });
            const itemCount = form.querySelector('[data-item-count]');
            const unitCount = form.querySelector('[data-unit-count]');
            const total = form.querySelector('[data-packer-total]');
            if (itemCount) itemCount.textContent = String(articles);
            if (unitCount) unitCount.textContent = String(units);
            if (total) total.textContent = money(cents / 100);
            const hiddenNote = form.querySelector('[data-hidden-selection]');
            if (hiddenNote) hiddenNote.hidden = !hiddenSelection;
            form.querySelector('.packer-summary')?.classList.toggle('has-selection', articles > 0);
            submit.disabled = articles === 0;
            const lineList = form.querySelector('[data-packing-lines]');
            if (lineList) {
                lineList.replaceChildren();
                if (!lines.length) {
                    const empty = document.createElement('p');
                    empty.className = 'field-help';
                    empty.textContent = 'Agrega productos para ver el resumen.';
                    lineList.append(empty);
                } else {
                    lines.forEach(line => {
                        const item = document.createElement('div');
                        item.className = 'packing-line';
                        const name = document.createElement('strong');
                        name.textContent = line.name;
                        const subtotal = document.createElement('strong');
                        subtotal.textContent = line.subtotal;
                        const amount = document.createElement('span');
                        amount.textContent = line.quantity + (line.quantity === 1 ? ' unidad' : ' unidades');
                        item.append(name, subtotal, amount);
                        lineList.append(item);
                    });
                }
            }
            // El número de pedido lo genera el servidor: con productos elegidos ya se puede crear.
            const step = articles ? 3 : 1;
            form.querySelectorAll('[data-packing-step]').forEach(node => {
                const value = Number(node.dataset.packingStep);
                node.classList.toggle('is-current', value === step);
                node.classList.toggle('is-done', value < step);
            });
        };
        rows.forEach(row => {
            const input = row.querySelector('[data-quantity]');
            row.querySelectorAll('[data-step]').forEach(button => {
                button.hidden = false;
                button.addEventListener('click', () => {
                    const current = Number(input.value) || 0;
                    input.value = Math.max(Number(input.min), Math.min(Number(input.max), Math.trunc(current) + Number(button.dataset.step)));
                    update();
                });
            });
            input?.addEventListener('input', update);
            input?.addEventListener('change', () => {
                if (input.value !== '' && Number.isFinite(Number(input.value))) input.value = Math.max(Number(input.min), Math.min(Number(input.max), Math.trunc(Number(input.value))));
                update();
            });
        });
        form.addEventListener('submit', event => { if (submit.disabled) event.preventDefault(); });
        document.addEventListener('ui:filter', update);
        window.addEventListener('pageshow', update);
        update();
        const summaryCard = form.querySelector('[data-packing-summary-card]');
        const summaryToggle = form.querySelector('[data-summary-toggle]');
        const setCollapsed = collapsed => {
            summaryCard?.classList.toggle('is-collapsed', collapsed);
            summaryToggle?.setAttribute('aria-expanded', String(!collapsed));
        };
        summaryToggle?.addEventListener('click', () => setCollapsed(!summaryCard.classList.contains('is-collapsed')));
        // En el celular el resumen es una hoja inferior: empieza cerrada para no tapar los productos.
        if (summaryCard && window.matchMedia('(max-width: 600px)').matches) setCollapsed(true);
        // Línea corta en la cabecera con lo elegido y el total, visible aunque el resumen esté cerrado.
        const mini = form.querySelector('[data-summary-mini]');
        const items = form.querySelector('[data-item-count]');
        const total = form.querySelector('[data-packer-total]');
        const refreshMini = () => {
            if (!mini || !items || !total) return;
            const n = Number(items.textContent) || 0;
            mini.textContent = n === 0 ? 'Sin productos' : `${n} ${n === 1 ? 'producto' : 'productos'} · ${total.textContent}`;
        };
        if (items && total) {
            const observer = new MutationObserver(refreshMini);
            [items, total].forEach(node => observer.observe(node, { childList: true, characterData: true, subtree: true }));
        }
        refreshMini();
    });

    // Datos locales como porcentaje o estado visual para gráficos que también tienen leyenda de texto.
    document.querySelectorAll('[data-chart]').forEach(chart => {
        const values = Array.from(chart.querySelectorAll('[data-chart-value]')).map(item => Number(item.dataset.chartValue) || 0);
        const sum = values.reduce((total, value) => total + value, 0);
        let start = 0;
        const colors = ['var(--brand-500)', 'var(--accent-sky)', 'var(--accent-amber)', 'var(--accent-coral)', 'var(--accent-violet)', '#98a69e'];
        const segments = values.map((value, index) => {
            const begin = start;
            start += sum ? value / sum * 100 : 0;
            const color = colors[index % colors.length];
            const legend = chart.querySelectorAll('[data-chart-value]')[index];
            if (legend) legend.style.setProperty('--legend-color', color);
            return color + ' ' + begin + '% ' + start + '%';
        });
        const visual = chart.querySelector('[data-donut]');
        if (visual) {
            visual.style.background = sum ? 'conic-gradient(' + segments.join(',') + ')' : 'conic-gradient(var(--rule) 0 100%)';
            const center = visual.querySelector('[data-donut-total]');
            if (center) center.textContent = String(sum);
        }
        chart.querySelectorAll('[data-chart-value]').forEach(item => {
            const value = Number(item.dataset.chartValue) || 0;
            const percent = sum ? Math.round(value / sum * 100) : 0;
            const output = item.querySelector('[data-chart-percent]');
            if (output) output.textContent = percent + '%';
        });
    });
    const featuredRows = Array.from(document.querySelectorAll('[data-featured-value]'));
    const featuredMaximum = Math.max(1, ...featuredRows.map(row => Number(row.dataset.featuredValue) || 0));
    featuredRows.forEach(row => {
        const bar = row.querySelector('[data-featured-bar]');
        if (bar) bar.style.setProperty('--bar-width', Math.max(4, Number(row.dataset.featuredValue) / featuredMaximum * 100) + '%');
    });
    // Barras de los KPI: el porcentaje viaja en data-kpi-progress porque el CSP bloquea style="" en el HTML.
    document.querySelectorAll('[data-kpi-progress]').forEach(bar => {
        const value = Number(bar.dataset.kpiProgress);
        if (Number.isFinite(value)) bar.style.setProperty('--kpi-progress', Math.min(Math.max(value, 0), 100) + '%');
    });

    // Fechas relativas para la tabla de pedidos y los atributos title conservan la fecha exacta.
    document.querySelectorAll('[data-relative-date]').forEach(element => {
        const date = new Date(element.dataset.relativeDate);
        if (Number.isNaN(date.getTime())) return;
        const seconds = Math.max(0, Math.floor((Date.now() - date.getTime()) / 1000));
        const minutes = Math.floor(seconds / 60);
        const hours = Math.floor(minutes / 60);
        const days = Math.floor(hours / 24);
        const label = seconds < 60 ? 'ahora' : minutes < 60 ? 'hace ' + minutes + ' min' : hours < 24 ? 'hace ' + hours + (hours === 1 ? ' h' : ' h') : days < 30 ? 'hace ' + days + (days === 1 ? ' día' : ' días') : element.textContent;
        element.textContent = label;
    });

    // Toasts: quedan como mensajes normales si JavaScript no está disponible.
    const messages = Array.from(document.querySelectorAll('.message-success[role="status"], .message-error[role="alert"]'));
    if (messages.length) {
        let stack = document.querySelector('.toast-stack');
        if (!stack) {
            stack = document.createElement('div');
            stack.className = 'toast-stack';
            stack.setAttribute('aria-label', 'Notificaciones');
            document.body.append(stack);
        }
        messages.forEach(message => {
            stack.append(message);
            if (message.querySelector('.message-close')) return;
            const close = document.createElement('button');
            close.type = 'button';
            close.className = 'message-close';
            close.setAttribute('aria-label', 'Cerrar notificación');
            close.textContent = '×';
            message.classList.add('dismissible-message');
            message.append(close);
            const progress = document.createElement('span');
            progress.className = 'message-progress';
            progress.setAttribute('aria-hidden', 'true');
            message.append(progress);
            let timer;
            const dismiss = () => {
                window.clearTimeout(timer);
                if (message.contains(document.activeElement)) document.querySelector('main')?.focus();
                message.classList.add('is-dismissing');
                window.setTimeout(() => message.remove(), motion.matches ? 220 : 0);
            };
            const schedule = () => {
                window.clearTimeout(timer);
                if (!message.classList.contains('message-success')) { progress.hidden = true; return; }
                progress.hidden = false;
                if (motion.matches) progress.animate([{ transform: 'scaleX(1)' }, { transform: 'scaleX(0)' }], { duration: 6000, easing: 'linear', fill: 'both' });
                else progress.hidden = true;
                timer = window.setTimeout(() => {
                    if (!message.matches(':hover') && !message.contains(document.activeElement)) dismiss();
                }, 6000);
            };
            close.addEventListener('click', dismiss);
            message.addEventListener('mouseenter', () => window.clearTimeout(timer));
            message.addEventListener('focusin', () => window.clearTimeout(timer));
            message.addEventListener('mouseleave', schedule);
            message.addEventListener('focusout', schedule);
            schedule();
        });
    }

    document.querySelectorAll('form').forEach(form => {
        form.addEventListener('submit', event => {
            if (event.defaultPrevented || form.dataset.submitting) return;
            form.dataset.submitting = 'true';
            form.setAttribute('aria-busy', 'true');
            if (form.method.toLowerCase() === 'get') document.body.classList.add('skeleton-active');
            const button = event.submitter || form.querySelector('button[type="submit"]');
            if (!button) return;
            button.dataset.originalText = button.textContent;
            button.setAttribute('aria-busy', 'true');
            button.setAttribute('aria-disabled', 'true');
            if (!form.closest('.login-form')) button.textContent = 'Guardando…';
        });
    });
    window.addEventListener('pageshow', () => {
        document.body.classList.remove('skeleton-active');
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

    if (motion.matches && root.classList.contains('js-anim')) {
        document.querySelectorAll('.ops-product-grid, .ops-kpis, .ops-table tbody, .home-service-grid').forEach(group => {
            Array.from(group.children).slice(0, 8).forEach((item, index) => {
                item.animate([{ opacity: .82, transform: 'translateY(7px)' }, { opacity: 1, transform: 'translateY(0)' }],
                    { duration: 220, delay: [0, 35, 65, 90][Math.min(index, 3)], easing: 'cubic-bezier(.23,1,.32,1)', fill: 'both' });
            });
        });
        document.querySelectorAll('[data-count]').forEach(element => {
            const value = Number(element.dataset.count);
            if (!Number.isFinite(value)) return;
            const finalText = element.textContent;
            const start = performance.now();
            const count = now => {
                if (!motion.matches) { element.textContent = finalText; return; }
                const progress = Math.min((now - start) / 500, 1);
                const current = value * (1 - (1 - progress) ** 3);
                element.textContent = element.hasAttribute('data-count-currency') ? money(current) : Math.round(current).toLocaleString('es-PE');
                if (progress < 1) window.requestAnimationFrame(count);
                else element.textContent = finalText;
            };
            window.requestAnimationFrame(count);
        });
    }
})();
