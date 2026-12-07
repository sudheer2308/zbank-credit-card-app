#!/usr/bin/env bash
# Starts MySQL, Kafka, observability, Eureka, gateway, services and the React UI.
set -euo pipefail
cd "$(dirname "$0")/.."
if [[ -f .env ]]; then
  set -a
  # shellcheck disable=SC1091
  source .env
  set +a
fi
mkdir -p logs
: > logs/pids

start() {
  local name=$1; shift
  echo "==> Starting $name (log: logs/$name.log)"
  nohup "$@" > "logs/$name.log" 2>&1 &
  echo $! >> logs/pids
}

wait_http() {
  local name=$1 url=$2
  echo -n "==> Waiting for $name "
  for i in $(seq 1 90); do
    local code
    code=$(curl -s -o /dev/null -w '%{http_code}' "$url" || true)
    if [ "$code" != "000" ]; then echo "(up, HTTP $code)"; return 0; fi
    echo -n "."; sleep 2
  done
  echo; echo "!! $name did not start, see logs/$name.log"; return 1
}

docker_services=(rag-db kafka loki grafana alloy)
if [[ "${USE_LOCAL_MYSQL:-false}" == "true" ]]; then
  echo "==> Using local MySQL on localhost:3306 (DB_USERNAME/DB_PASSWORD must be valid)"
else
  docker_services=(mysql "${docker_services[@]}")
fi
echo "==> Starting Docker services: ${docker_services[*]}"
docker compose up -d "${docker_services[@]}"
if [[ "${USE_LOCAL_MYSQL:-false}" != "true" ]]; then
  echo "==> Waiting for MySQL"
  for i in $(seq 1 60); do (echo > /dev/tcp/127.0.0.1/3306) 2>/dev/null && break; sleep 2; done
fi
echo "==> Waiting for Kafka"
for i in $(seq 1 60); do (echo > /dev/tcp/127.0.0.1/9092) 2>/dev/null && break; sleep 2; done
echo "==> Waiting for PGVector"
for i in $(seq 1 60); do (echo > /dev/tcp/127.0.0.1/5433) 2>/dev/null && break; sleep 2; done

echo "==> Building backend (tests skipped; run 'mvn test' separately)"
mvn -q clean install -DskipTests

export LOG_FIRST_PIN=${LOG_FIRST_PIN:-false}  # opt in only for local demos; Alloy may ingest service logs
start service-registry mvn -q -pl service-registry spring-boot:run
wait_http service-registry http://localhost:8761/actuator/health

start application-service mvn -q -pl application-service spring-boot:run
start credit-rating-service mvn -q -pl credit-rating-service spring-boot:run
start card-service mvn -q -pl card-service spring-boot:run
start api-gateway mvn -q -pl api-gateway spring-boot:run
wait_http application-service http://localhost:8081/actuator/health
wait_http credit-rating-service http://localhost:8082/actuator/health
wait_http card-service http://localhost:8083/actuator/health
wait_http api-gateway http://localhost:8080/actuator/health

echo "==> Starting UI"
(cd frontend && [ -d node_modules ] || npm install --no-audit --no-fund)
start ui bash -c 'cd frontend && npm run dev -- --host'

echo
echo "Ready:  UI http://localhost:5173 · Gateway http://localhost:8080 · Eureka http://localhost:8761"
echo "        Grafana http://localhost:3000 (local default admin/admin; configure GRAFANA_PASSWORD)"
echo "        Stop everything: ./scripts/stop-all.sh"
