#!/usr/bin/env bash
# Runs the Postman collection against the app started with "docker compose up -d --build --wait".
# Creates an admin first, which the API does not allow, so the admin requests run too.
# Usage: bash postman/run.sh [base URL]
set -euo pipefail
cd "$(dirname "$0")/.."

base_url="${1:-http://localhost:8080}"
admin_email="postman-admin-$(date +%s)@example.com"
admin_password="$(od -An -N16 -tx1 /dev/urandom | tr -d ' \n')"

curl --fail-with-body --silent --show-error --output /dev/null "$base_url/api/auth/register" \
  -H 'Content-Type: application/json' \
  -d "{\"email\":\"$admin_email\",\"password\":\"$admin_password\",\"firstName\":\"Postman\",\"lastName\":\"Admin\",\"role\":\"ATTENDEE\"}"
docker compose exec -T postgres psql -U postgres -d event_platform -v ON_ERROR_STOP=1 -q \
  -c "UPDATE users SET role = 'ADMIN' WHERE email = '$admin_email'"

npx --yes newman@6.2.3 run postman/event-ticketing.postman_collection.json \
  --env-var "baseUrl=$base_url" \
  --env-var "adminEmail=$admin_email" \
  --env-var "adminPassword=$admin_password"
