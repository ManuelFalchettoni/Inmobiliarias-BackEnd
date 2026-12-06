-- Version de los tokens de cada usuario: va adentro del JWT y JwtFilter la compara con esta.
-- Cambiar la contraseña la sube y corta las sesiones abiertas. Arranca en 0 para todos, igual que
-- los tokens viejos sin version, asi nadie queda deslogueado al aplicarla
ALTER TABLE `users` ADD COLUMN `token_version` int NOT NULL DEFAULT 0;
