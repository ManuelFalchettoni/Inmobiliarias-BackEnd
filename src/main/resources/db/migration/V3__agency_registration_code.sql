-- Codigo de registro de cada inmobiliaria: POST /api/auth/register lo pide y la cuenta nueva queda
-- como AGENT de esa inmobiliaria. A las que ya existen se les da uno al azar (hexadecimal); se
-- puede cambiar con PATCH /api/agencies/{id}/registration-code
ALTER TABLE `agencies` ADD COLUMN `registration_code` varchar(8) NULL;

UPDATE `agencies`
SET `registration_code` = UPPER(SUBSTRING(SHA2(CONCAT(`id`, '-', UUID(), '-', RAND()), 256), 1, 8));

-- Un cambio por ALTER: TiDB no deja modificar una columna y agregarle un indice en el mismo
ALTER TABLE `agencies` MODIFY `registration_code` varchar(8) NOT NULL;

ALTER TABLE `agencies`
    ADD CONSTRAINT `uk_agencies_registration_code` UNIQUE (`registration_code`);

-- El rol USER desaparece. Uno con inmobiliaria (lo habia creado la inmobiliaria misma) pasa a AGENT
UPDATE `users` SET `rol` = 'AGENT' WHERE `rol` = 'USER' AND `agency_id` IS NOT NULL;

-- Los que quedaron sin inmobiliaria (los USER del registro viejo) no podian ver nada: se borran,
-- junto con sus tokens de "olvide mi contraseña". El ADMIN es el unico que no tiene inmobiliaria
DELETE FROM `password_reset_tokens`
WHERE `user_id` IN (SELECT `id` FROM (SELECT `id` FROM `users` WHERE `rol` <> 'ADMIN' AND `agency_id` IS NULL) AS loose);

DELETE FROM `users` WHERE `rol` <> 'ADMIN' AND `agency_id` IS NULL;

-- Desde aca la base no deja guardar un usuario suelto
ALTER TABLE `users`
    ADD CONSTRAINT `chk_users_agency` CHECK (`rol` = 'ADMIN' OR `agency_id` IS NOT NULL);
