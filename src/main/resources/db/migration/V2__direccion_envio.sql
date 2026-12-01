ALTER TABLE usuarios ADD COLUMN IF NOT EXISTS direccion VARCHAR(255);
UPDATE usuarios
SET direccion = 'Dirección pendiente de registro'
WHERE direccion IS NULL OR TRIM(direccion) = '';
ALTER TABLE usuarios ALTER COLUMN direccion SET NOT NULL;

ALTER TABLE detalle_paquete ADD COLUMN IF NOT EXISTS direccion_envio VARCHAR(255);
UPDATE detalle_paquete d
SET direccion_envio = COALESCE(u.direccion, 'Dirección pendiente de registro')
FROM paquete p
LEFT JOIN usuarios u ON u.id_usuarios = p.id_usuario
WHERE d.id_paquete = p.id_paquete
  AND (d.direccion_envio IS NULL OR TRIM(d.direccion_envio) = '');
UPDATE detalle_paquete
SET direccion_envio = 'Dirección pendiente de registro'
WHERE direccion_envio IS NULL OR TRIM(direccion_envio) = '';
ALTER TABLE detalle_paquete ALTER COLUMN direccion_envio SET NOT NULL;
