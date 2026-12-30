#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
KEYSTORE_PATH="${ROOT_DIR}/serverpulse-release.jks"
PROPS_PATH="${ROOT_DIR}/keystore.properties"
ALIAS="${1:-serverpulse}"

if [[ -f "${KEYSTORE_PATH}" ]]; then
  echo "Keystore already exists at ${KEYSTORE_PATH}. Refusing to overwrite." >&2
  exit 1
fi

echo "==> Generating release keystore at ${KEYSTORE_PATH} (alias: ${ALIAS})"
read -rsp "Enter keystore password: " STORE_PASS; echo
read -rsp "Enter key password (leave blank to reuse keystore password): " KEY_PASS; echo
KEY_PASS="${KEY_PASS:-$STORE_PASS}"

keytool -genkey -v \
  -keystore "${KEYSTORE_PATH}" \
  -alias "${ALIAS}" \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000 \
  -storepass "${STORE_PASS}" \
  -keypass "${KEY_PASS}"

cat > "${PROPS_PATH}" <<EOF
storeFile=serverpulse-release.jks
storePassword=${STORE_PASS}
keyAlias=${ALIAS}
keyPassword=${KEY_PASS}
EOF
chmod 0600 "${PROPS_PATH}" "${KEYSTORE_PATH}"

echo "==> Wrote ${PROPS_PATH} (mode 0600, gitignored)."
echo "    Build signed release APK with:"
echo "    JAVA_HOME=/snap/android-studio/current/jbr ANDROID_HOME=/home/nas/Android/Sdk ./gradlew test assembleRelease"
