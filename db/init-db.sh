#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
SQL_FILE="${ROOT_DIR}/migrations/v1/V1__init.sql"
CONTAINER_NAME="wp-inspector-db"
DB_NAME="wp-inspector"
DB_USER="wp-inspector"

echo "Starting wp-inspector database container..."
docker compose -f "${ROOT_DIR}/docker-compose.yml" up -d

echo "Waiting for PostgreSQL..."
until docker exec -i "${CONTAINER_NAME}" pg_isready -U "${DB_USER}" -d "${DB_NAME}" > /dev/null 2>&1; do
  sleep 1
done

if [ ! -f "${SQL_FILE}" ]; then
  echo "Missing migration: ${SQL_FILE}"
  exit 1
fi

echo "Applying ${SQL_FILE}..."
cat "${SQL_FILE}" | docker exec -i "${CONTAINER_NAME}" psql -U "${DB_USER}" -d "${DB_NAME}"

echo "Database schema applied."
