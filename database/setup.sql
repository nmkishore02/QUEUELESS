-- QUEUELESS - one-time database setup.
-- Run once as a MySQL administrator (for example root) in MySQL Workbench.
-- Replace CHANGE_ME with a password of your choice and put the same value in
-- backend/application-local.properties (DB_PASSWORD).
--
-- Tables are NOT created here. Flyway creates them when the backend starts.

CREATE DATABASE IF NOT EXISTS queueless
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

CREATE USER IF NOT EXISTS 'queueless_app'@'localhost' IDENTIFIED BY 'CHANGE_ME';

-- The application user can only touch the queueless schema (least privilege).
GRANT ALL PRIVILEGES ON queueless.* TO 'queueless_app'@'localhost';

FLUSH PRIVILEGES;
