-- Esquema inicial: el que generaba Hibernate desde las entidades (ddl-auto) al pasar a Flyway.
-- No se edita: cada cambio de esquema va en un V2__..., V3__... nuevo.
-- Las tablas van en orden alfabetico, no de dependencia: por eso se apagan los chequeos de FK mientras se crean

SET FOREIGN_KEY_CHECKS = 0;

CREATE TABLE `agencies` (
  `active` bit(1) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `updated_at` datetime(6) NOT NULL,
  `cuit` varchar(13) NOT NULL,
  `phone_number` varchar(15) NOT NULL,
  `company_name` varchar(30) NOT NULL,
  `public_name` varchar(30) NOT NULL,
  `address` varchar(40) NOT NULL,
  `icon` varchar(50) DEFAULT NULL,
  `email` varchar(100) NOT NULL,
  `socials` varchar(255) DEFAULT NULL,
  `weburl` varchar(255) DEFAULT NULL,
  `status` varchar(30) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK95enu0fos1e12f62woobjaqjc` (`cuit`),
  UNIQUE KEY `UKth3o7xm02r4s5j8f3u9ptf5r6` (`phone_number`),
  UNIQUE KEY `UKdlyvn8hw5egq97tqeehy809sa` (`company_name`),
  UNIQUE KEY `UKl1dqy1k4pjf659c76u1mf8eo` (`address`),
  UNIQUE KEY `UK7v6f8j0n3fqc3uoj6cnrx4spm` (`email`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `contract_parties` (
  `contract_id` bigint NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `people_id` bigint NOT NULL,
  `comments` varchar(255) DEFAULT NULL,
  `role` varchar(30) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `crm_alerts` (
  `alert_date` datetime(6) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `crm_property_id` bigint NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `notified_at` datetime(6) DEFAULT NULL,
  `user_id` bigint NOT NULL,
  `message` text NOT NULL,
  `status` varchar(30) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `crm_history` (
  `created_at` datetime(6) NOT NULL,
  `crm_property_id` bigint NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `comments` text,
  `type` varchar(30) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `crm_offers` (
  `amount` decimal(15,2) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `crm_property_id` bigint NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `updated_at` datetime(6) NOT NULL,
  `currency` varchar(30) NOT NULL,
  `status` varchar(30) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `crm_properties` (
  `created_at` datetime(6) NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `people_id` bigint NOT NULL,
  `property_id` bigint NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `user_id` bigint NOT NULL,
  `stage` varchar(30) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `email_templates` (
  `body` text NOT NULL,
  `id` varchar(255) NOT NULL,
  `subject` varchar(255) NOT NULL,
  `template_key` varchar(50) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK61i0otj4u7pb9tcamb71b7lco` (`template_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `password_reset_tokens` (
  `created_at` datetime(6) NOT NULL,
  `expires_at` datetime(6) NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `used_at` datetime(6) DEFAULT NULL,
  `user_id` bigint NOT NULL,
  `token_hash` varchar(64) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKajre85ybxavf1tt4omkrs5p6g` (`token_hash`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `people` (
  `agency_id` bigint NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `updated_at` datetime(6) NOT NULL,
  `dni` varchar(10) DEFAULT NULL,
  `cuit` varchar(13) DEFAULT NULL,
  `phone` varchar(15) NOT NULL,
  `email` varchar(100) NOT NULL,
  `name` varchar(100) NOT NULL,
  `address` varchar(150) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKbfu9psab9rf9eksqa6m8smpe6` (`agency_id`,`dni`),
  UNIQUE KEY `UKj88t6b2f4nc62x4xblc6xpucx` (`agency_id`,`cuit`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `properties` (
  `active` bit(1) NOT NULL,
  `construction_year` int DEFAULT NULL,
  `floor_number` int DEFAULT NULL,
  `latitude` double DEFAULT NULL,
  `longitude` double DEFAULT NULL,
  `rooms` int NOT NULL,
  `size` int NOT NULL,
  `agency_id` bigint DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `updated_at` datetime(6) NOT NULL,
  `province` varchar(50) NOT NULL,
  `city` varchar(100) NOT NULL,
  `county` varchar(100) DEFAULT NULL,
  `address` varchar(150) NOT NULL,
  `occupancy` varchar(30) NOT NULL,
  `property_condition` varchar(30) NOT NULL,
  `type` varchar(30) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `property_contracts` (
  `amount` decimal(15,2) NOT NULL,
  `end_date` date DEFAULT NULL,
  `start_date` date NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `property_id` bigint NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `documenturl` varchar(255) NOT NULL,
  `currency` varchar(10) NOT NULL,
  `status` varchar(30) NOT NULL,
  `type` varchar(30) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `property_owners` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `people_id` bigint NOT NULL,
  `property_id` bigint NOT NULL,
  `comments` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `property_photos` (
  `photo_position` int NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `property_id` bigint NOT NULL,
  `uploaded_at` datetime(6) NOT NULL,
  `object_key` varchar(50) NOT NULL,
  `photo_name` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FK69e7h1tdhx9au151deyhuov0e` (`property_id`),
  CONSTRAINT `FK69e7h1tdhx9au151deyhuov0e` FOREIGN KEY (`property_id`) REFERENCES `properties` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `property_prices` (
  `amount` decimal(15,2) NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `property_id` bigint NOT NULL,
  `currency` varchar(10) NOT NULL,
  `operation_type` varchar(30) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKbtm266eh4rwptggp9mt0tgevb` (`property_id`,`operation_type`),
  CONSTRAINT `FKloahnowjjl4e9ubxxc3y9g57h` FOREIGN KEY (`property_id`) REFERENCES `properties` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `users` (
  `active` bit(1) NOT NULL,
  `agency_id` bigint DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `updated_at` datetime(6) NOT NULL,
  `cuit` varchar(13) DEFAULT NULL,
  `phone_number` varchar(15) NOT NULL,
  `license` varchar(20) DEFAULT NULL,
  `email` varchar(100) NOT NULL,
  `name` varchar(100) NOT NULL,
  `password` varchar(255) NOT NULL,
  `rol` varchar(30) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK9q63snka3mdh91as4io72espi` (`phone_number`),
  UNIQUE KEY `UK6dotkott2kjsp8vw4d0m25fb7` (`email`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

SET FOREIGN_KEY_CHECKS = 1;
