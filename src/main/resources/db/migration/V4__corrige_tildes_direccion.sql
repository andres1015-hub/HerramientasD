-- La dirección por defecto del primer administrador se guardó mal codificada
-- ("DirecciÃ³n" en lugar de "Dirección") antes de corregir application.properties.
-- Se arregla el usuario y las direcciones copiadas a los pedidos ya creados.
-- Solo se toca ese texto exacto: las direcciones reales no cambian.
UPDATE usuarios
SET direccion = 'Dirección pendiente de registro'
WHERE direccion = 'DirecciÃ³n pendiente de registro';

UPDATE detalle_paquete
SET direccion_envio = 'Dirección pendiente de registro'
WHERE direccion_envio = 'DirecciÃ³n pendiente de registro';
