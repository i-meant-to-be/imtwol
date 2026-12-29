#!/usr/bin/env bash
set -euo pipefail
umask 077

VALIDATE_ONLY="false"
if [ "$#" -gt 1 ]; then
  echo "::error::Usage: $0 [--validate-only]" >&2
  exit 1
fi
if [ "$#" -eq 1 ]; then
  case "$1" in
    --validate-only)
      VALIDATE_ONLY="true"
      ;;
    *)
      echo "::error::Unknown option: $1 (supported: --validate-only)" >&2
      exit 1
      ;;
  esac
fi

WORK_TEMP_DIR="${RUNNER_TEMP:-$(mktemp -d)}"
CREATED_TEMP_DIR="false"
if [ -z "${RUNNER_TEMP:-}" ]; then
  CREATED_TEMP_DIR="true"
fi

TMP_PREFIX="${WORK_TEMP_DIR}/play-internal-$$"
AUTH_HEADER_FILE="${TMP_PREFIX}-auth.header"
RESPONSE_BODY_FILE="${TMP_PREFIX}-response.body"
TRACK_PAYLOAD_FILE="${TMP_PREFIX}-track.json"

API_BASE_URL="${PLAY_API_BASE_URL:-https://androidpublisher.googleapis.com}"
API_BASE_URL="${API_BASE_URL%/}"

APP_ID=""
EDIT_ID=""
EDIT_COMMITTED="false"
HTTP_STATUS=""

cleanup() {
  if [ -n "${EDIT_ID}" ] && [ "${EDIT_COMMITTED}" != "true" ] && [ -f "${AUTH_HEADER_FILE}" ] && [ -n "${APP_ID}" ]; then
    curl -sS --connect-timeout 5 --max-time 15 -o /dev/null -X DELETE \
      -H @"${AUTH_HEADER_FILE}" \
      "${API_BASE_URL}/androidpublisher/v3/applications/${APP_ID}/edits/${EDIT_ID}" || true
  fi
  rm -f "${AUTH_HEADER_FILE}" "${RESPONSE_BODY_FILE}" "${TRACK_PAYLOAD_FILE}"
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

normalize_upper() {
  printf '%s' "$1" | tr -d '[:space:]' | tr '[:lower:]' '[:upper:]'
}

normalize_lower() {
  printf '%s' "$1" | tr -d '[:space:]' | tr '[:upper:]' '[:lower:]'
}

play_api_request() {
  local method="$1"
  local url="$2"
  shift 2

  : > "${RESPONSE_BODY_FILE}"
  HTTP_STATUS="$(
    curl -sS \
      --connect-timeout 15 \
      --max-time 60 \
      -o "${RESPONSE_BODY_FILE}" \
      -w '%{http_code}' \
      -X "${method}" \
      -H @"${AUTH_HEADER_FILE}" \
      "$@" \
      "${url}"
  )"
}

report_api_error() {
  local step_name="$1"
  local detail=""

  if [ -s "${RESPONSE_BODY_FILE}" ]; then
    detail="$(jq -r 'if type == "object" and (.error | type == "object") then (.error.message // (.error | tostring)) elif type == "object" and has("error") then (.error | tostring) else empty end' "${RESPONSE_BODY_FILE}" 2>/dev/null | tr '\r\n' ' ' || true)"
    if [ -z "${detail}" ]; then
      detail="$(head -c 500 "${RESPONSE_BODY_FILE}" | tr '\r\n' ' ')"
    fi
  fi

  echo "::error::Google Play API '${step_name}' failed (HTTP ${HTTP_STATUS:-unknown}): ${detail:-no response body}" >&2
}

write_summary() {
  local status_label="$1"
  local detail_line="$2"

  if [ -z "${GITHUB_STEP_SUMMARY:-}" ]; then
    return 0
  fi

  {
    echo "## Google Play Internal Upload Summary"
    echo ""
    echo "- **Status**: ${status_label}"
    echo "- **Application ID**: \`${APP_ID}\`"
    echo "- **Track**: \`${PLAY_TRACK}\`"
    echo "- **Version**: \`${VERSION_NAME}\` (\`versionCode = ${VERSION_CODE}\`)"
    echo "- **Commit**: \`${COMMIT_SHA}\`"
    echo "- **Artifact**: \`${ARTIFACT_FILE}\`"
    echo "- **AAB SHA-256**: \`${ACTUAL_AAB_SHA256}\`"
    echo "- **Upload Cert SHA-256**: \`${UPLOAD_CERT_SHA256}\`"
    if [ -n "${EFFECTIVE_RUN_URL}" ]; then
      echo "- **Release Workflow Run**: ${EFFECTIVE_RUN_URL}"
    fi
    if [ -n "${detail_line}" ]; then
      echo "- **Detail**: ${detail_line}"
    fi
  } >> "${GITHUB_STEP_SUMMARY}"
}

require_non_empty "SIGNED_OUTPUT_DIR"
require_non_empty "EXPECTED_APPLICATION_ID"
require_non_empty "EXPECTED_COMMIT_SHA"

METADATA_PATH="${SIGNED_OUTPUT_DIR}/release-metadata.json"
if [ ! -s "${METADATA_PATH}" ]; then
  echo "::error::Release metadata file not found or empty: ${METADATA_PATH}" >&2
  exit 1
fi

APP_ID="$(jq -er '.applicationId | strings | select(length > 0)' "${METADATA_PATH}")"
ARTIFACT_FILE="$(jq -er '.artifactFile | strings | select(length > 0)' "${METADATA_PATH}")"
COMMIT_SHA="$(jq -er '.commitSha | strings | select(length > 0)' "${METADATA_PATH}")"
VERSION_CODE="$(jq -er '.versionCode | numbers | tostring' "${METADATA_PATH}")"
VERSION_NAME="$(jq -er '.versionName | strings | select(length > 0)' "${METADATA_PATH}")"
UPLOAD_CERT_SHA256="$(jq -er '.uploadCertSha256 | strings | select(length > 0)' "${METADATA_PATH}")"
EXPECTED_AAB_SHA256="$(jq -er '.aabSha256 | strings | select(length > 0)' "${METADATA_PATH}")"
METADATA_RUN_URL="$(jq -r '.workflowRunUrl // ""' "${METADATA_PATH}")"
EFFECTIVE_RUN_URL="${RELEASE_RUN_URL:-${METADATA_RUN_URL}}"

if [ "${APP_ID}" != "${EXPECTED_APPLICATION_ID}" ]; then
  echo "::error::Application ID mismatch. Expected='${EXPECTED_APPLICATION_ID}', Actual='${APP_ID}'." >&2
  exit 1
fi

if [ "${COMMIT_SHA}" != "${EXPECTED_COMMIT_SHA}" ]; then
  echo "::error::Commit SHA mismatch. Expected='${EXPECTED_COMMIT_SHA}', Actual='${COMMIT_SHA}'." >&2
  exit 1
fi

if [[ ! "${VERSION_CODE}" =~ ^[1-9][0-9]*$ ]]; then
  echo "::error::Invalid versionCode in metadata: '${VERSION_CODE}'." >&2
  exit 1
fi

UPLOAD_CERT_SHA256="$(normalize_upper "${UPLOAD_CERT_SHA256}")"
if [[ ! "${UPLOAD_CERT_SHA256}" =~ ^([0-9A-F]{2}:){31}[0-9A-F]{2}$ ]]; then
  echo "::error::Invalid uploadCertSha256 format in metadata: '${UPLOAD_CERT_SHA256}'." >&2
  exit 1
fi

EXPECTED_AAB_SHA256="$(normalize_lower "${EXPECTED_AAB_SHA256}")"
if [[ ! "${EXPECTED_AAB_SHA256}" =~ ^[0-9a-f]{64}$ ]]; then
  echo "::error::Invalid aabSha256 format in metadata: '${EXPECTED_AAB_SHA256}'." >&2
  exit 1
fi

if [[ "${ARTIFACT_FILE}" == */* ]] || [[ "${ARTIFACT_FILE}" == *\\* ]] || [ "${ARTIFACT_FILE}" = "." ] || [ "${ARTIFACT_FILE}" = ".." ] || [[ "${ARTIFACT_FILE}" != *.aab ]]; then
  echo "::error::Invalid artifactFile name in metadata: '${ARTIFACT_FILE}'." >&2
  exit 1
fi

SIGNED_AAB_PATH="${SIGNED_OUTPUT_DIR}/${ARTIFACT_FILE}"
if [ ! -s "${SIGNED_AAB_PATH}" ]; then
  echo "::error::Signed AAB file not found or empty: ${SIGNED_AAB_PATH}" >&2
  exit 1
fi

if command -v sha256sum >/dev/null 2>&1; then
  ACTUAL_AAB_SHA256="$(sha256sum "${SIGNED_AAB_PATH}" | awk '{ print $1 }')"
else
  ACTUAL_AAB_SHA256="$(shasum -a 256 "${SIGNED_AAB_PATH}" | awk '{ print $1 }')"
fi
ACTUAL_AAB_SHA256="$(normalize_lower "${ACTUAL_AAB_SHA256}")"

if [ "${ACTUAL_AAB_SHA256}" != "${EXPECTED_AAB_SHA256}" ]; then
  echo "::error::Signed AAB SHA-256 mismatch. Expected=${EXPECTED_AAB_SHA256}, Actual=${ACTUAL_AAB_SHA256}" >&2
  exit 1
fi

echo "Verified signed AAB integrity: ${ARTIFACT_FILE} (appId=${APP_ID}, version=${VERSION_NAME}, versionCode=${VERSION_CODE}, sha256=${ACTUAL_AAB_SHA256})"

if [ "${VALIDATE_ONLY}" = "true" ]; then
  exit 0
fi

PLAY_TRACK="${PLAY_TRACK:-internal}"
PLAY_RELEASE_STATUS="${PLAY_RELEASE_STATUS:-completed}"
require_non_empty "GOOGLE_PLAY_ACCESS_TOKEN"

if [ "${PLAY_TRACK}" != "internal" ]; then
  echo "::error::Unsupported PLAY_TRACK '${PLAY_TRACK}'. This script only targets 'internal'." >&2
  exit 1
fi

if [ "${PLAY_RELEASE_STATUS}" != "completed" ]; then
  echo "::error::Unsupported PLAY_RELEASE_STATUS '${PLAY_RELEASE_STATUS}'. Expected 'completed'." >&2
  exit 1
fi

printf 'Authorization: Bearer %s\n' "${GOOGLE_PLAY_ACCESS_TOKEN}" > "${AUTH_HEADER_FILE}"
chmod 600 "${AUTH_HEADER_FILE}"

# 1. Open a temporary Google Play Developer API edit session.
play_api_request "POST" \
  "${API_BASE_URL}/androidpublisher/v3/applications/${APP_ID}/edits" \
  -H "Content-Type: application/json" \
  --data '{}'

if [[ ! "${HTTP_STATUS}" =~ ^2[0-9]{2}$ ]]; then
  report_api_error "edits.insert"
  exit 1
fi

EDIT_ID="$(jq -er '.id | strings | select(length > 0)' "${RESPONSE_BODY_FILE}")"
echo "Opened Google Play edit session: ${EDIT_ID}"

# 2. Check whether versionCode is already reflected on the internal track (idempotency guard).
play_api_request "GET" \
  "${API_BASE_URL}/androidpublisher/v3/applications/${APP_ID}/edits/${EDIT_ID}/tracks/${PLAY_TRACK}"

if [[ "${HTTP_STATUS}" =~ ^2[0-9]{2}$ ]]; then
  EXISTING_RELEASE="$(
    jq -c --arg vc "${VERSION_CODE}" \
      '[.releases[]? | select((.versionCodes // []) | map(tostring) | index($vc) != null)] | first // empty' \
      "${RESPONSE_BODY_FILE}"
  )"
  if [ -n "${EXISTING_RELEASE}" ]; then
    EXISTING_STATUS="$(printf '%s' "${EXISTING_RELEASE}" | jq -r '.status // "unknown"')"
    EXISTING_NAME="$(printf '%s' "${EXISTING_RELEASE}" | jq -r '.name // "(unnamed)"')"
    echo "Version code ${VERSION_CODE} is already reflected on track '${PLAY_TRACK}' (status=${EXISTING_STATUS}, releaseName=${EXISTING_NAME}). Skipping upload to prevent duplicate release."
    write_summary \
      "Skipped (already reflected on \`${PLAY_TRACK}\` track)" \
      "Existing release \`${EXISTING_NAME}\` with status \`${EXISTING_STATUS}\`; no duplicate release created."
    exit 0
  fi
elif [ "${HTTP_STATUS}" != "404" ]; then
  report_api_error "edits.tracks.get(${PLAY_TRACK})"
  exit 1
fi

# 3. Check other tracks and bundle library so an already-spent versionCode fails clearly before uploading.
play_api_request "GET" \
  "${API_BASE_URL}/androidpublisher/v3/applications/${APP_ID}/edits/${EDIT_ID}/tracks"

if [[ ! "${HTTP_STATUS}" =~ ^2[0-9]{2}$ ]]; then
  report_api_error "edits.tracks.list"
  exit 1
fi

OTHER_TRACKS="$(
  jq -r --arg vc "${VERSION_CODE}" --arg internal "${PLAY_TRACK}" \
    '[.tracks[]? | select(.track != $internal) | select((.releases // []) | any((.versionCodes // []) | map(tostring) | index($vc) != null)) | .track] | join(", ")' \
    "${RESPONSE_BODY_FILE}"
)"
if [ -n "${OTHER_TRACKS}" ]; then
  echo "::error::Version code ${VERSION_CODE} is already assigned to other Google Play track(s): ${OTHER_TRACKS}. Bump APPLICATION_VERSION_CODE before uploading." >&2
  exit 1
fi

play_api_request "GET" \
  "${API_BASE_URL}/androidpublisher/v3/applications/${APP_ID}/edits/${EDIT_ID}/bundles"

if [[ ! "${HTTP_STATUS}" =~ ^2[0-9]{2}$ ]]; then
  report_api_error "edits.bundles.list"
  exit 1
fi

EXISTING_BUNDLE="$(
  jq -c --arg vc "${VERSION_CODE}" \
    '[.bundles[]? | select((.versionCode | tostring) == $vc)] | first // empty' \
    "${RESPONSE_BODY_FILE}"
)"
if [ -n "${EXISTING_BUNDLE}" ]; then
  echo "::error::Bundle versionCode=${VERSION_CODE} already exists in Google Play bundle library (not currently on '${PLAY_TRACK}' track). Inspect Play Console or bump APPLICATION_VERSION_CODE." >&2
  exit 1
fi

# 4. Upload verified signed AAB.
play_api_request "POST" \
  "${API_BASE_URL}/upload/androidpublisher/v3/applications/${APP_ID}/edits/${EDIT_ID}/bundles?uploadType=media" \
  --connect-timeout 30 \
  --max-time 300 \
  -H "Content-Type: application/octet-stream" \
  --data-binary "@${SIGNED_AAB_PATH}"

if [[ ! "${HTTP_STATUS}" =~ ^2[0-9]{2}$ ]]; then
  report_api_error "edits.bundles.upload"
  exit 1
fi

UPLOADED_VERSION_CODE="$(jq -er '.versionCode | tostring' "${RESPONSE_BODY_FILE}")"
if [ "${UPLOADED_VERSION_CODE}" != "${VERSION_CODE}" ]; then
  echo "::error::Uploaded bundle versionCode mismatch. Expected=${VERSION_CODE}, PlayAPI=${UPLOADED_VERSION_CODE}" >&2
  exit 1
fi

UPLOADED_SHA256="$(jq -r '.sha256 // ""' "${RESPONSE_BODY_FILE}")"
if [ -n "${UPLOADED_SHA256}" ]; then
  UPLOADED_SHA256="$(normalize_lower "${UPLOADED_SHA256}")"
  if [ "${UPLOADED_SHA256}" != "${ACTUAL_AAB_SHA256}" ]; then
    echo "::error::Uploaded bundle SHA-256 mismatch. Expected=${ACTUAL_AAB_SHA256}, PlayAPI=${UPLOADED_SHA256}" >&2
    exit 1
  fi
fi

echo "Uploaded AAB bundle to edit ${EDIT_ID} (versionCode=${UPLOADED_VERSION_CODE})."

# 5. Assign bundle to the internal testing track.
RELEASE_NAME="${VERSION_NAME} (${VERSION_CODE})"
jq -n \
  --arg track "${PLAY_TRACK}" \
  --arg name "${RELEASE_NAME}" \
  --arg versionCode "${VERSION_CODE}" \
  --arg status "${PLAY_RELEASE_STATUS}" \
  '{
    track: $track,
    releases: [
      {
        name: $name,
        versionCodes: [$versionCode],
        status: $status
      }
    ]
  }' > "${TRACK_PAYLOAD_FILE}"

play_api_request "PUT" \
  "${API_BASE_URL}/androidpublisher/v3/applications/${APP_ID}/edits/${EDIT_ID}/tracks/${PLAY_TRACK}" \
  -H "Content-Type: application/json" \
  --data-binary "@${TRACK_PAYLOAD_FILE}"

if [[ ! "${HTTP_STATUS}" =~ ^2[0-9]{2}$ ]]; then
  report_api_error "edits.tracks.update(${PLAY_TRACK})"
  exit 1
fi

# 6. Commit edit to make the internal testing release live for internal testers.
play_api_request "POST" \
  "${API_BASE_URL}/androidpublisher/v3/applications/${APP_ID}/edits/${EDIT_ID}:commit" \
  -H "Content-Length: 0"

if [[ ! "${HTTP_STATUS}" =~ ^2[0-9]{2}$ ]]; then
  report_api_error "edits.commit"
  exit 1
fi

EDIT_COMMITTED="true"
echo "Committed Google Play edit ${EDIT_ID}: ${APP_ID} v${VERSION_NAME} (versionCode=${VERSION_CODE}) released to '${PLAY_TRACK}' with status '${PLAY_RELEASE_STATUS}'."

write_summary \
  "Uploaded and committed (\`${PLAY_RELEASE_STATUS}\`)" \
  "Release \`${RELEASE_NAME}\` committed in edit \`${EDIT_ID}\`."
