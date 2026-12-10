-- Alta de inmobiliarias desde la web: POST /api/agency-signup-requests crea la inmobiliaria (PENDING)
-- y su usuario AGENCY, y a Zaguan le llega un mail con un link para aprobarla o rechazarla.
-- signup_token_hash es el SHA-256 del token de ese link; mientras no sea null, la inmobiliaria
-- espera la aprobacion y sus usuarios no pueden entrar
-- Un cambio por ALTER, como en V3, por TiDB
ALTER TABLE `agencies` ADD COLUMN `signup_token_hash` varchar(64) NULL;

ALTER TABLE `agencies`
    ADD CONSTRAINT `uk_agencies_signup_token_hash` UNIQUE (`signup_token_hash`);

-- La plantilla vieja (solo los datos, sin link) la reemplaza AGENCY_SIGNUP_REVIEW
DELETE FROM `email_templates` WHERE `template_key` = 'AGENCY_SIGNUP_REQUEST';
