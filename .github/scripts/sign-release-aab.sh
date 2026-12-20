#!/usr/bin/env bash
set -euo pipefail
umask 077

WORK_TEMP_DIR="${RUNNER_TEMP:-$(mktemp -d)}"
CREATED_TEMP_DIR="false"
if [ -z "${RUNNER_TEMP:-}" ]; then
  CREATED_TEMP_DIR="true"
fi
KEYSTORE_PATH="${WORK_TEMP_DIR}/upload-keystore.jks"

cleanup() {
  rm -f "${KEYSTORE_PATH}"
  if [ "${CREATED_TEMP_DIR}" = "true" ]; then
    rm -rf "${WORK_TEMP_DIR}"
  fi
}
trap cleanup EXIT

require_non_empty() {
  local var_name="$1"
  local var_value="${!var_name:-}"
  if [ -z "${var_value}" ]; then
    echo "::error::Missing required environment variable: ${var_name}" >&2
    exit 1
  fi
}

normalize_sha256() {
  printf '%s' "$1" | tr -d '[:space:]' | tr '[:lower:]' '[:upper:]'
}

require_non_empty "UNSIGNED_AAB_PATH"
require_non_empty "OUTPUT_DIR"
require_non_empty "PLAY_UPLOAD_KEYSTORE_BASE64"
require_non_empty "PLAY_UPLOAD_STORE_PASSWORD"
require_non_empty "PLAY_UPLOAD_KEY_PASSWORD"
require_non_empty "PLAY_UPLOAD_KEY_ALIAS"
require_non_empty "PLAY_UPLOAD_CERT_SHA256"
require_non_empty "RELEASE_COMMIT_SHA"
require_non_empty "RELEASE_VERSION_CODE"
require_non_empty "RELEASE_VERSION_NAME"

if [ ! -s "${UNSIGNED_AAB_PATH}" ]; then
  echo "::error::Unsigned AAB file not found or empty: ${UNSIGNED_AAB_PATH}" >&2
  exit 1
fi

if [[ ! "${RELEASE_VERSION_CODE}" =~ ^[1-9][0-9]*$ ]]; then
  echo "::error::Invalid RELEASE_VERSION_CODE: ${RELEASE_VERSION_CODE}" >&2
  exit 1
fi

EXPECTED_SHA256="$(normalize_sha256 "${PLAY_UPLOAD_CERT_SHA256}")"
if [[ ! "${EXPECTED_SHA256}" =~ ^([0-9A-F]{2}:){31}[0-9A-F]{2}$ ]]; then
  echo "::error::PLAY_UPLOAD_CERT_SHA256 must be a colon-separated 32-byte SHA-256 fingerprint." >&2
  exit 1
fi

# Decode Base64 keystore into isolated temporary storage outside the workspace.
printf '%s' "${PLAY_UPLOAD_KEYSTORE_BASE64}" | tr -d '[:space:]' | base64 --decode > "${KEYSTORE_PATH}"
chmod 600 "${KEYSTORE_PATH}"

if [ ! -s "${KEYSTORE_PATH}" ]; then
  echo "::error::Decoded keystore is empty." >&2
  exit 1
fi

# Verify keystore entry fingerprint and detect public key algorithm before signing.
KEYTOOL_OUTPUT="$(
  LC_ALL=C keytool -list -v \
    -keystore "${KEYSTORE_PATH}" \
    -storepass:env PLAY_UPLOAD_STORE_PASSWORD \
    -alias "${PLAY_UPLOAD_KEY_ALIAS}"
)"

KEYSTORE_SHA256="$(
  printf '%s\n' "${KEYTOOL_OUTPUT}" \
    | awk '/^[[:space:]]*SHA256:[[:space:]]*/ && !found { print $2; found=1 }' \
    | tr -d '\r'
)"
KEYSTORE_SHA256="$(normalize_sha256 "${KEYSTORE_SHA256}")"

if [ -z "${KEYSTORE_SHA256}" ]; then
  echo "::error::Failed to extract SHA-256 fingerprint from keystore alias '${PLAY_UPLOAD_KEY_ALIAS}'." >&2
  exit 1
fi

if [ "${KEYSTORE_SHA256}" != "${EXPECTED_SHA256}" ]; then
  echo "::error::Upload keystore SHA-256 mismatch. Expected=${EXPECTED_SHA256}, Actual=${KEYSTORE_SHA256}" >&2
  exit 1
fi

KEY_ALGO_LINE="$(
  printf '%s\n' "${KEYTOOL_OUTPUT}" \
    | awk -F': ' '/Subject Public Key Algorithm:/ && !found { print $2; found=1 }' \
    | tr -d '\r'
)"

SIGALG_ARGS=()
case "${KEY_ALGO_LINE}" in
  *RSA*)
    SIGALG_ARGS=(-sigalg SHA256withRSA)
    ;;
  *EC*)
    SIGALG_ARGS=(-sigalg SHA256withECDSA)
    ;;
  *DSA*)
    SIGALG_ARGS=(-sigalg SHA256withDSA)
    ;;
  *)
    echo "::warning::Unrecognized public key algorithm '${KEY_ALGO_LINE}'; falling back to jarsigner default."
    ;;
esac

mkdir -p "${OUTPUT_DIR}"
SHORT_SHA="${RELEASE_COMMIT_SHA:0:7}"
SAFE_VERSION_NAME="$(printf '%s' "${RELEASE_VERSION_NAME}" | tr -c 'A-Za-z0-9._-' '-')"
SIGNED_AAB_NAME="imtwol-v${SAFE_VERSION_NAME}-${RELEASE_VERSION_CODE}-${SHORT_SHA}.aab"
SIGNED_AAB_PATH="${OUTPUT_DIR}/${SIGNED_AAB_NAME}"
METADATA_PATH="${OUTPUT_DIR}/release-metadata.json"

cp "${UNSIGNED_AAB_PATH}" "${SIGNED_AAB_PATH}"

jarsigner \
  -keystore "${KEYSTORE_PATH}" \
  -storepass:env PLAY_UPLOAD_STORE_PASSWORD \
  -keypass:env PLAY_UPLOAD_KEY_PASSWORD \
  -digestalg SHA-256 \
  ${SIGALG_ARGS[@]+"${SIGALG_ARGS[@]}"} \
  "${SIGNED_AAB_PATH}" \
  "${PLAY_UPLOAD_KEY_ALIAS}"

# Verify archive signature (without -strict, which rejects valid self-signed Play upload certs)
# and ensure no unsigned entries, expired signer cert, or unexpected extra signers exist.
VERIFY_OUTPUT="$(LC_ALL=C jarsigner -verify "${SIGNED_AAB_PATH}")"
if ! printf '%s\n' "${VERIFY_OUTPUT}" | grep -q '^jar verified\.'; then
  rm -f "${SIGNED_AAB_PATH}"
  echo "::error::Signed AAB failed jarsigner verification." >&2
  exit 1
fi
if printf '%s\n' "${VERIFY_OUTPUT}" | grep -qi 'unsigned entries'; then
  rm -f "${SIGNED_AAB_PATH}"
  echo "::error::Signed AAB contains unsigned entries." >&2
  exit 1
fi
if printf '%s\n' "${VERIFY_OUTPUT}" | grep -qi 'signer certificate has expired'; then
  rm -f "${SIGNED_AAB_PATH}"
  echo "::error::Signed AAB signer certificate has expired." >&2
  exit 1
fi

PRINTCERT_OUTPUT="$(LC_ALL=C keytool -printcert -jarfile "${SIGNED_AAB_PATH}")"
if printf '%s\n' "${PRINTCERT_OUTPUT}" | grep -q '^Signer #2:'; then
  rm -f "${SIGNED_AAB_PATH}"
  echo "::error::Signed AAB contains multiple signers; expected single Play upload key signature." >&2
  exit 1
fi

AAB_CERT_SHA256="$(
  printf '%s\n' "${PRINTCERT_OUTPUT}" \
    | awk '/^[[:space:]]*SHA256:[[:space:]]*/ && !found { print $2; found=1 }' \
    | tr -d '\r'
)"
AAB_CERT_SHA256="$(normalize_sha256 "${AAB_CERT_SHA256}")"

if [ -z "${AAB_CERT_SHA256}" ] || [ "${AAB_CERT_SHA256}" != "${EXPECTED_SHA256}" ]; then
  rm -f "${SIGNED_AAB_PATH}"
  echo "::error::Signed AAB certificate SHA-256 mismatch. Expected=${EXPECTED_SHA256}, Actual=${AAB_CERT_SHA256:-none}" >&2
  exit 1
fi

if command -v sha256sum >/dev/null 2>&1; then
  AAB_FILE_SHA256="$(sha256sum "${SIGNED_AAB_PATH}" | awk '{ print $1 }')"
else
  AAB_FILE_SHA256="$(shasum -a 256 "${SIGNED_AAB_PATH}" | awk '{ print $1 }')"
fi

SIGNED_AT_UTC="$(date -u +"%Y-%m-%dT%H:%M:%SZ")"
APPLICATION_ID="${RELEASE_APPLICATION_ID:-com.imeanttobe.wol}"
RUN_URL=""
if [ -n "${GITHUB_SERVER_URL:-}" ] && [ -n "${GITHUB_REPOSITORY:-}" ] && [ -n "${GITHUB_RUN_ID:-}" ]; then
  RUN_URL="${GITHUB_SERVER_URL}/${GITHUB_REPOSITORY}/actions/runs/${GITHUB_RUN_ID}"
fi

if command -v jq >/dev/null 2>&1; then
  jq -n \
    --arg applicationId "${APPLICATION_ID}" \
    --arg artifactFile "${SIGNED_AAB_NAME}" \
    --arg commitSha "${RELEASE_COMMIT_SHA}" \
    --argjson versionCode "${RELEASE_VERSION_CODE}" \
    --arg versionName "${RELEASE_VERSION_NAME}" \
    --arg uploadCertSha256 "${AAB_CERT_SHA256}" \
    --arg aabSha256 "${AAB_FILE_SHA256}" \
    --arg signedAtUtc "${SIGNED_AT_UTC}" \
    --arg workflowRunUrl "${RUN_URL}" \
    '{
      applicationId: $applicationId,
      artifactFile: $artifactFile,
      commitSha: $commitSha,
      versionCode: $versionCode,
      versionName: $versionName,
      uploadCertSha256: $uploadCertSha256,
      aabSha256: $aabSha256,
      signedAtUtc: $signedAtUtc,
      workflowRunUrl: $workflowRunUrl
    }' > "${METADATA_PATH}"
else
  cat > "${METADATA_PATH}" <<EOF
{
  "applicationId": "${APPLICATION_ID}",
  "artifactFile": "${SIGNED_AAB_NAME}",
  "commitSha": "${RELEASE_COMMIT_SHA}",
  "versionCode": ${RELEASE_VERSION_CODE},
  "versionName": "${RELEASE_VERSION_NAME}",
  "uploadCertSha256": "${AAB_CERT_SHA256}",
  "aabSha256": "${AAB_FILE_SHA256}",
  "signedAtUtc": "${SIGNED_AT_UTC}",
  "workflowRunUrl": "${RUN_URL}"
}
EOF
fi

echo "Signed AAB verified successfully: ${SIGNED_AAB_NAME}"
echo "Upload certificate SHA-256: ${AAB_CERT_SHA256}"
echo "AAB file SHA-256: ${AAB_FILE_SHA256}"

if [ -n "${GITHUB_STEP_SUMMARY:-}" ]; then
  {
    echo "## Signed Release AAB Summary"
    echo ""
    echo "- **Application ID**: \`${APPLICATION_ID}\`"
    echo "- **Artifact**: \`${SIGNED_AAB_NAME}\`"
    echo "- **Commit**: \`${RELEASE_COMMIT_SHA}\`"
    echo "- **Version**: \`${RELEASE_VERSION_NAME}\` (\`versionCode = ${RELEASE_VERSION_CODE}\`)"
    echo "- **Upload Cert SHA-256**: \`${AAB_CERT_SHA256}\`"
    echo "- **AAB SHA-256**: \`${AAB_FILE_SHA256}\`"
    echo "- **Signed At (UTC)**: \`${SIGNED_AT_UTC}\`"
  } >> "${GITHUB_STEP_SUMMARY}"
fi
