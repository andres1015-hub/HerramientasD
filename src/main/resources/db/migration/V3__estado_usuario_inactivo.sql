-- Corrige el nombre del estado de usuario: INNACTIVO -> INACTIVO.
UPDATE usuarios SET estado = 'INACTIVO' WHERE estado = 'INNACTIVO';
