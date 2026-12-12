#!/bin/sh
set -eu

umask 077

WORK_DIR="/tmp/work"
POSTGRES_DIR="/certs/postgres"
APP_DIR="/certs/app"
POSTGRES_UID="${POSTGRES_UID:-70}"
POSTGRES_GID="${POSTGRES_GID:-70}"
APP_UID="${APP_UID:-10001}"
APP_GID="${APP_GID:-10001}"

cleanup() {
  rm -rf "$WORK_DIR"
}
trap cleanup EXIT HUP INT TERM

rm -rf "$WORK_DIR"
mkdir -p "$WORK_DIR" "$POSTGRES_DIR" "$APP_DIR"
chmod 0700 "$WORK_DIR"

# Clear any stale certificate material before generating a fresh ephemeral set.
find "$POSTGRES_DIR" -mindepth 1 -delete
find "$APP_DIR" -mindepth 1 -delete

cat > "$WORK_DIR/ca.cnf" <<'EOF'
[req]
distinguished_name = dn
x509_extensions = v3_ca
prompt = no

[dn]
CN = merkhet-ephemeral-ca

[v3_ca]
subjectKeyIdentifier = hash
authorityKeyIdentifier = keyid:always,issuer
basicConstraints = critical,CA:TRUE,pathlen:0
keyUsage = critical,keyCertSign,cRLSign
EOF

cat > "$WORK_DIR/server.cnf" <<'EOF'
[req]
distinguished_name = dn
prompt = no

[dn]
CN = postgres

[v3_server]
subjectKeyIdentifier = hash
authorityKeyIdentifier = keyid,issuer
basicConstraints = critical,CA:FALSE
keyUsage = critical,digitalSignature
extendedKeyUsage = serverAuth
subjectAltName = DNS:postgres,DNS:localhost,IP:127.0.0.1
EOF

cat > "$WORK_DIR/client.cnf" <<'EOF'
[req]
distinguished_name = dn
prompt = no

[dn]
CN = merkhet

[v3_client]
subjectKeyIdentifier = hash
authorityKeyIdentifier = keyid,issuer
basicConstraints = critical,CA:FALSE
keyUsage = critical,digitalSignature
extendedKeyUsage = clientAuth
EOF

# 1. Generate 7-day ECDSA P-256 ephemeral CA
openssl genpkey -algorithm EC \
  -pkeyopt ec_paramgen_curve:prime256v1 \
  -pkeyopt ec_param_enc:named_curve \
  -out "$WORK_DIR/ca.key"
openssl req -new -x509 -days 7 -sha256 \
  -key "$WORK_DIR/ca.key" \
  -config "$WORK_DIR/ca.cnf" \
  -out "$WORK_DIR/ca.crt"

# 2. Generate and sign PostgreSQL server certificate
openssl genpkey -algorithm EC \
  -pkeyopt ec_paramgen_curve:prime256v1 \
  -pkeyopt ec_param_enc:named_curve \
  -out "$WORK_DIR/server.key"
openssl req -new -sha256 \
  -key "$WORK_DIR/server.key" \
  -config "$WORK_DIR/server.cnf" \
  -out "$WORK_DIR/server.csr"
openssl x509 -req -days 7 -sha256 \
  -in "$WORK_DIR/server.csr" \
  -CA "$WORK_DIR/ca.crt" \
  -CAkey "$WORK_DIR/ca.key" \
  -CAcreateserial \
  -CAserial "$WORK_DIR/ca.srl" \
  -extfile "$WORK_DIR/server.cnf" \
  -extensions v3_server \
  -out "$WORK_DIR/server.crt"

# 3. Generate and sign Merkhet client certificate + unencrypted PKCS#8 DER key
openssl genpkey -algorithm EC \
  -pkeyopt ec_paramgen_curve:prime256v1 \
  -pkeyopt ec_param_enc:named_curve \
  -out "$WORK_DIR/client.key"
openssl req -new -sha256 \
  -key "$WORK_DIR/client.key" \
  -config "$WORK_DIR/client.cnf" \
  -out "$WORK_DIR/client.csr"
openssl x509 -req -days 7 -sha256 \
  -in "$WORK_DIR/client.csr" \
  -CA "$WORK_DIR/ca.crt" \
  -CAkey "$WORK_DIR/ca.key" \
  -CAcreateserial \
  -CAserial "$WORK_DIR/ca.srl" \
  -extfile "$WORK_DIR/client.cnf" \
  -extensions v3_client \
  -out "$WORK_DIR/client.crt"
openssl pkcs8 -topk8 -nocrypt \
  -in "$WORK_DIR/client.key" \
  -outform DER \
  -out "$WORK_DIR/client.pk8"

# 4. Install isolated PostgreSQL credentials
cp "$WORK_DIR/ca.crt" "$POSTGRES_DIR/ca.crt"
cp "$WORK_DIR/server.crt" "$POSTGRES_DIR/server.crt"
cp "$WORK_DIR/server.key" "$POSTGRES_DIR/server.key"
chmod 0750 "$POSTGRES_DIR"
chmod 0444 "$POSTGRES_DIR/ca.crt" "$POSTGRES_DIR/server.crt"
chmod 0600 "$POSTGRES_DIR/server.key"
chown -R "${POSTGRES_UID}:${POSTGRES_GID}" "$POSTGRES_DIR"

# 5. Install isolated App client credentials
cp "$WORK_DIR/ca.crt" "$APP_DIR/ca.crt"
cp "$WORK_DIR/client.crt" "$APP_DIR/client.crt"
cp "$WORK_DIR/client.pk8" "$APP_DIR/client.pk8"
chmod 0750 "$APP_DIR"
chmod 0444 "$APP_DIR/ca.crt" "$APP_DIR/client.crt"
chmod 0400 "$APP_DIR/client.pk8"
chown -R "${APP_UID}:${APP_GID}" "$APP_DIR"

# 6. Explicitly remove CA private key and PEM client key before exit (also guarded by EXIT trap)
rm -f "$WORK_DIR/ca.key" "$WORK_DIR/client.key"
cleanup
