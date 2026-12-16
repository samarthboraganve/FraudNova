#!/bin/bash
# Runs once, the first time the MySQL container initialises an empty data volume.
# Creates one database and one dedicated user per microservice.
# Each user can ONLY touch its own database -> database-per-service is enforced by MySQL itself.
set -e

mysql -uroot -p"${MYSQL_ROOT_PASSWORD}" <<-EOSQL
    CREATE DATABASE IF NOT EXISTS users_db         CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
    CREATE DATABASE IF NOT EXISTS transactions_db  CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
    CREATE DATABASE IF NOT EXISTS fraud_db         CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
    CREATE DATABASE IF NOT EXISTS notifications_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

    CREATE USER IF NOT EXISTS 'users_svc'@'%'         IDENTIFIED BY '${USERS_DB_PASSWORD}';
    CREATE USER IF NOT EXISTS 'transactions_svc'@'%'  IDENTIFIED BY '${TRANSACTIONS_DB_PASSWORD}';
    CREATE USER IF NOT EXISTS 'fraud_svc'@'%'         IDENTIFIED BY '${FRAUD_DB_PASSWORD}';
    CREATE USER IF NOT EXISTS 'notifications_svc'@'%' IDENTIFIED BY '${NOTIFICATIONS_DB_PASSWORD}';

    GRANT ALL PRIVILEGES ON users_db.*         TO 'users_svc'@'%';
    GRANT ALL PRIVILEGES ON transactions_db.*  TO 'transactions_svc'@'%';
    GRANT ALL PRIVILEGES ON fraud_db.*         TO 'fraud_svc'@'%';
    GRANT ALL PRIVILEGES ON notifications_db.* TO 'notifications_svc'@'%';

    FLUSH PRIVILEGES;
EOSQL
