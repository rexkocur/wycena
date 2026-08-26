#!/usr/bin/env bash
set -euo pipefail

project_root=$(cd "$(dirname "$0")/.." && pwd)
runtime_dir="$project_root/backend/.runtime"
truststore="$runtime_dir/rcn-truststore"
certificate="$runtime_dir/certum-dv-tls-g2-r39.pem"
java_home=${JAVA_HOME:-$(dirname "$(dirname "$(command -v java)")")}

mkdir -p "$runtime_dir"
cp "$java_home/lib/security/cacerts" "$truststore"

printf '' | openssl s_client -connect mapy.geoportal.gov.pl:443 \
  -servername mapy.geoportal.gov.pl -showcerts 2>/dev/null |
  awk '/BEGIN CERTIFICATE/{number++} number == 2 {print} /END CERTIFICATE/ && number == 2 {exit}' > "$certificate"

if ! openssl x509 -in "$certificate" -noout -subject | grep -q 'Certum DV TLS G2 R39 CA'; then
  echo "Nieoczekiwany certyfikat pośredni RCN; truststore nie został zmieniony." >&2
  rm -f "$truststore" "$certificate"
  exit 1
fi

keytool -importcert -noprompt -trustcacerts \
  -alias certum-dv-tls-g2-r39 \
  -file "$certificate" \
  -keystore "$truststore" \
  -storepass changeit

echo "Truststore utworzony: $truststore"
echo "Uruchom backend z:"
echo "JAVA_TOOL_OPTIONS=\"-Djavax.net.ssl.trustStore=$truststore -Djavax.net.ssl.trustStorePassword=changeit\" mvn -f backend/pom.xml spring-boot:run"