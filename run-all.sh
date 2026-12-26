#!/usr/bin/env bash
# Master setup: build (if needed) and start all RH SOA services + the web front.

# Clean up stale instances from previous runs of this script.
pkill -f "catalina.sh run" 2>/dev/null || true
pkill -f "org.apache.catalina.startup.Bootstrap" 2>/dev/null || true
for jar in candidature-service.jar entretien-service.jar acces-materiel-service.jar onboarding-orchestrator.jar; do
  pkill -f "$jar" 2>/dev/null || true
done
sleep 2
# Usage: ./run-all.sh            (default ports 8081..8084)
#        PORT_BASE=18081 ./run-all.sh   (avoid a busy port 8081)
#        DEBUG_ENDPOINTS=true ./run-all.sh  (enable /debug/erreur routes)
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
cd "$ROOT"

BASE="${PORT_BASE:-8081}"
# Refuse to start a second instance if services are already running on the target ports.
if curl -sf "http://localhost:${BASE}/health" >/dev/null 2>&1; then
  echo "Services already running on port ${BASE}. Stop the previous instance first (Ctrl+C)."
  exit 0
fi
# Auto-fallback if the requested base port is already in use (e.g. 8081 taken by another app on this machine).
if (echo > /dev/tcp/localhost/${BASE}) 2>/dev/null; then
  echo "Port ${BASE} is already in use. Falling back to 18081."
  echo "(Set PORT_BASE=... to choose another base port.)"
  BASE=18081
fi
P_CAND="$BASE"
P_ENTR="$((BASE+1))"
P_SOAP="$((BASE+2))"
P_ORCH="$((BASE+3))"
TOMCAT_HOME="${TOMCAT_HOME:-/tmp/apache-tomcat-10.1.34}"

CAND_URL="http://localhost:${P_CAND}"
ENTR_URL="http://localhost:${P_ENTR}"
SOAP_URL="http://localhost:${P_SOAP}/ws/acces-materiel"
ORCH_URL="http://localhost:${P_ORCH}"

# --- toolchain check ---
command -v java >/dev/null || { echo "java not found"; exit 1; }
command -v mvn  >/dev/null || { echo "mvn not found"; exit 1; }

# --- build if jars are missing ---
if [ ! -f src/candidature-service/target/candidature-service.jar ] || \
   [ ! -f src/entretien-service/target/entretien-service.jar ] || \
   [ ! -f src/acces-materiel-service/target/acces-materiel-service.jar ] || \
   [ ! -f src/onboarding-orchestrator/target/onboarding-orchestrator.jar ] || \
   [ ! -f frontend-jsp/target/rh-portal.war ]; then
  echo "Building project (mvn clean verify)..."
  mvn --batch-mode clean verify
fi

# --- Tomcat: download if missing ---
if [ ! -x "$TOMCAT_HOME/bin/catalina.sh" ]; then
  echo "Downloading Tomcat 10.1..."
  TMP_TAR="/tmp/apache-tomcat-10.1.34.tar.gz"
  [ -f "$TMP_TAR" ] || wget -q "https://archive.apache.org/dist/tomcat/tomcat-10/v10.1.34/bin/apache-tomcat-10.1.34.tar.gz" -O "$TMP_TAR"
  tar -xzf "$TMP_TAR" -C /tmp
fi

# deploy war
cp frontend-jsp/target/rh-portal.war "$TOMCAT_HOME/webapps/rh-portal.war"

PIDS=()
cleanup() {
  echo ""
  echo "Stopping services..."
  for pid in "${PIDS[@]}"; do kill "$pid" 2>/dev/null || true; done
  "$TOMCAT_HOME/bin/catalina.sh" stop >/dev/null 2>&1 || true
  pkill -f "org.apache.catalina.startup.Bootstrap" 2>/dev/null || true
  for jar in candidature-service.jar entretien-service.jar acces-materiel-service.jar onboarding-orchestrator.jar; do
    pkill -f "$jar" 2>/dev/null || true
  done
  wait 2>/dev/null || true
}
trap cleanup EXIT INT TERM

mkdir -p data

echo "Starting candidature-service on ${P_CAND}..."
DEBUG_ENDPOINTS="${DEBUG_ENDPOINTS:-false}" java -DPORT="${P_CAND}" -jar src/candidature-service/target/candidature-service.jar >/tmp/rh-candidature.log 2>&1 &
PIDS+=($!)

echo "Starting entretien-service on ${P_ENTR}..."
DEBUG_ENDPOINTS="${DEBUG_ENDPOINTS:-false}" CANDIDATURE_SERVICE_URL="${CAND_URL}" java -DPORT="${P_ENTR}" -jar src/entretien-service/target/entretien-service.jar >/tmp/rh-entretien.log 2>&1 &
PIDS+=($!)

echo "Starting acces-materiel-service (SOAP) on ${P_SOAP}..."
java -DPORT="${P_SOAP}" -jar src/acces-materiel-service/target/acces-materiel-service.jar >/tmp/rh-soap.log 2>&1 &
PIDS+=($!)

# wait for SOAP WSDL before starting the orchestrator (it parses the WSDL at startup)
for i in $(seq 1 20); do
  if curl -sf "${SOAP_URL}?wsdl" >/dev/null 2>&1; then break; fi
  sleep 1
done

echo "Starting onboarding-orchestrator on ${P_ORCH}..."
CANDIDATURE_SERVICE_URL="${CAND_URL}" ENTRETIEN_SERVICE_URL="${ENTR_URL}" ACCES_MATERIEL_WSDL="${SOAP_URL}?wsdl" \
  java -DPORT="${P_ORCH}" -jar src/onboarding-orchestrator/target/onboarding-orchestrator.jar >/tmp/rh-onboarding.log 2>&1 &
PIDS+=($!)

echo "Waiting for backends to be ready..."
READY=0
for i in $(seq 1 30); do
  if curl -sf "${CAND_URL}/health" >/dev/null 2>&1 && curl -sf "${ENTR_URL}/health" >/dev/null 2>&1 && \
     curl -sf "${SOAP_URL}?wsdl" >/dev/null 2>&1 && curl -sf "${ORCH_URL}/health" >/dev/null 2>&1; then
    READY=1
    break
  fi
  sleep 1
done

if [ "$READY" != "1" ]; then
  echo ""
  echo "ERROR: backends did not become ready. Logs:"
  for f in /tmp/rh-candidature.log /tmp/rh-entretien.log /tmp/rh-soap.log /tmp/rh-onboarding.log; do
    echo "--- $f ---"; tail -5 "$f" 2>/dev/null
  done
  exit 1
fi

# Wait for port 8080 to be free (previous Tomcat may still be shutting down).
for i in $(seq 1 20); do
  if ! (echo > /dev/tcp/localhost/8080) 2>/dev/null; then break; fi
  sleep 1
done
if (echo > /dev/tcp/localhost/8080) 2>/dev/null; then
  echo "ERROR: port 8080 is still in use. Free it and retry."
  exit 1
fi

echo "Starting Tomcat on 8080..."
CANDIDATURE_SERVICE_URL="${CAND_URL}" ENTRETIEN_SERVICE_URL="${ENTR_URL}" ONBOARDING_SERVICE_URL="${ORCH_URL}" \
  "$TOMCAT_HOME/bin/catalina.sh" run >/tmp/rh-tomcat.log 2>&1 &
PIDS+=($!)

# Wait for the front to be reachable.
for i in $(seq 1 30); do
  if curl -sf http://localhost:8080/rh-portal/ >/dev/null 2>&1; then break; fi
  sleep 1
done
if ! curl -sf http://localhost:8080/rh-portal/ >/dev/null 2>&1; then
  echo "ERROR: front not reachable on 8080. Check /tmp/rh-tomcat.log"
  tail -10 /tmp/rh-tomcat.log
  exit 1
fi

echo ""
echo "=============================================="
echo "  RH SOA - tout est demarre"
echo "  Front  : http://localhost:8080/rh-portal/"
echo "  Candidature : ${CAND_URL}"
echo "  Entretien   : ${ENTR_URL}"
echo "  SOAP WSDL   : ${SOAP_URL}?wsdl"
echo "  Onboarding  : ${ORCH_URL}"
echo "  Logs        : /tmp/rh-*.log"
if [ "$BASE" != "8081" ]; then
  echo "  Postman: set candidatureUrl=${CAND_URL}, entretienUrl=${ENTR_URL}, soapUrl=${SOAP_URL}, onboardingUrl=${ORCH_URL}"
fi
echo "  Ctrl+C pour tout arreter"
echo "=============================================="

# keep running
wait