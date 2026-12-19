#!/usr/bin/env bash
set -uo pipefail

DIAG_DIR="build/reports/emulator-diagnostics"
TEST_START_TS=$(date +%s)

EMULATOR_BOOT_SEC="N/A"
if [ -n "${RUNNER_TEMP:-}" ] && [ -f "$RUNNER_TEMP/emulator-boot-start.ts" ]; then
  BOOT_START_TS=$(tr -d '[:space:]' < "$RUNNER_TEMP/emulator-boot-start.ts")
  if [[ "$BOOT_START_TS" =~ ^[0-9]+$ ]]; then
    EMULATOR_BOOT_SEC=$((TEST_START_TS - BOOT_START_TS))
  fi
fi

if [ -n "${RUNNER_TEMP:-}" ] && [ -f "$RUNNER_TEMP/snapshot-boot-sec.txt" ]; then
  RAW_SNAP_SEC=$(tr -d '[:space:]' < "$RUNNER_TEMP/snapshot-boot-sec.txt")
  if [[ "$RAW_SNAP_SEC" =~ ^[0-9]+$ ]]; then
    SNAPSHOT_BOOT_DISPLAY="${RAW_SNAP_SEC}s"
  else
    SNAPSHOT_BOOT_DISPLAY="N/A"
  fi
elif [ "${AVD_CACHE_HIT:-false}" = "true" ]; then
  SNAPSHOT_BOOT_DISPLAY="skipped (cache hit)"
else
  SNAPSHOT_BOOT_DISPLAY="N/A"
fi

echo "=== Connected Android Device ==="
timeout 15 adb devices -l || true
DEVICE_API=$(timeout 15 adb shell getprop ro.build.version.sdk 2>/dev/null | tr -d '\r')
DEVICE_ABI=$(timeout 15 adb shell getprop ro.product.cpu.abi 2>/dev/null | tr -d '\r')
DEVICE_FINGERPRINT=$(timeout 15 adb shell getprop ro.build.fingerprint 2>/dev/null | tr -d '\r')
echo "API=${DEVICE_API:-unknown} ABI=${DEVICE_ABI:-unknown} FINGERPRINT=${DEVICE_FINGERPRINT:-unknown}"

./gradlew --stacktrace --continue :app:connectedDebugAndroidTest :feature:connectedDebugAndroidTest
GRADLE_EXIT=$?

TEST_END_TS=$(date +%s)
TEST_EXEC_SEC=$((TEST_END_TS - TEST_START_TS))

export EMULATOR_BOOT_SEC
export SNAPSHOT_BOOT_DISPLAY
export TEST_EXEC_SEC
export GRADLE_EXIT

python3 - <<'PY'
import os
import sys
import xml.etree.ElementTree as ET
from pathlib import Path


def parse_int(value) -> int:
    try:
        return int(value)
    except (TypeError, ValueError):
        return 0


modules = [
    (":app", Path("app/build/outputs/androidTest-results/connected")),
    (":feature", Path("feature/build/outputs/androidTest-results/connected")),
]

results = []
failed_cases = []
missing_modules = []

for name, root in modules:
    tests = failures = errors = skipped = 0
    xml_files = sorted(root.rglob("*.xml")) if root.exists() else []
    for xml_file in xml_files:
        try:
            tree = ET.parse(xml_file)
        except ET.ParseError:
            continue
        elem = tree.getroot()
        suites = [elem] if elem.tag == "testsuite" else list(elem.findall(".//testsuite"))
        for suite in suites:
            tests += parse_int(suite.attrib.get("tests", 0))
            failures += parse_int(suite.attrib.get("failures", 0))
            errors += parse_int(suite.attrib.get("errors", 0))
            skipped += parse_int(suite.attrib.get("skipped", 0))
            for case in suite.findall("testcase"):
                if case.find("failure") is not None or case.find("error") is not None:
                    cls = case.attrib.get("classname", "unknown")
                    test_name = case.attrib.get("name", "unknown")
                    failed_cases.append(f"{name} `{cls}#{test_name}`")
    passed = max(0, tests - failures - errors - skipped)
    results.append((name, tests, passed, failures, errors, skipped, len(xml_files)))
    if tests == 0:
        missing_modules.append(name)

total_tests = sum(r[1] for r in results)
total_passed = sum(r[2] for r in results)
total_failures = sum(r[3] for r in results)
total_errors = sum(r[4] for r in results)
total_skipped = sum(r[5] for r in results)

build_sec = os.environ.get("BUILD_DURATION_SEC", "N/A")
build_display = f"{build_sec}s" if build_sec.isdigit() else build_sec
boot_sec = os.environ.get("EMULATOR_BOOT_SEC", "N/A")
boot_display = f"{boot_sec}s" if boot_sec.isdigit() else boot_sec
snap_display = os.environ.get("SNAPSHOT_BOOT_DISPLAY", "N/A")
test_exec_sec = os.environ.get("TEST_EXEC_SEC", "N/A")
test_exec_display = f"{test_exec_sec}s" if test_exec_sec.isdigit() else test_exec_sec
cache_hit = os.environ.get("AVD_CACHE_HIT", "unknown")
api = os.environ.get("EMULATOR_API_LEVEL", "unknown")
target = os.environ.get("EMULATOR_TARGET", "unknown")
arch = os.environ.get("EMULATOR_ARCH", "unknown")
profile = os.environ.get("EMULATOR_PROFILE", "unknown")
gradle_exit = parse_int(os.environ.get("GRADLE_EXIT", "1"))

lines = [
    "## Android Instrumented Test Summary",
    "",
    f"- **System image**: `system-images;android-{api};{target};{arch}` (`{profile}`)",
    f"- **AVD & system-image cache hit**: `{cache_hit}`",
    f"- **Gradle exit code**: `{gradle_exit}`",
    "",
    "### Phase Timings",
    "| Phase | Duration |",
    "| --- | ---: |",
    f"| APK build (`:app` + `:feature`) | {build_display} |",
    f"| AVD snapshot cold boot | {snap_display} |",
    f"| Emulator boot (test run) | {boot_display} |",
    f"| Instrumented test execution | {test_exec_display} |",
    "",
    "### Test Results by Module",
    "| Module | Executed | Passed | Failed | Errors | Skipped | XML files |",
    "| --- | ---: | ---: | ---: | ---: | ---: | ---: |",
]

for name, tests, passed, failures, errors, skipped, xml_count in results:
    lines.append(f"| `{name}` | {tests} | {passed} | {failures} | {errors} | {skipped} | {xml_count} |")

lines.append(
    f"| **Total** | **{total_tests}** | **{total_passed}** | **{total_failures}** | **{total_errors}** | **{total_skipped}** | - |"
)

if missing_modules:
    lines.append("")
    lines.append(f":warning: **Zero instrumented tests executed in**: {', '.join(missing_modules)}")

if failed_cases:
    lines.append("")
    lines.append("### Failed Test Cases")
    for item in failed_cases[:20]:
        lines.append(f"- {item}")
    if len(failed_cases) > 20:
        lines.append(f"- ... and {len(failed_cases) - 20} more failed test case(s)")

summary = "\n".join(lines) + "\n"
print(summary)

summary_path = os.environ.get("GITHUB_STEP_SUMMARY")
if summary_path:
    with open(summary_path, "a", encoding="utf-8") as fh:
        fh.write(summary)

sys.exit(2 if missing_modules else 0)
PY
SUMMARY_EXIT=$?

if [ -n "${RUNNER_TEMP:-}" ]; then
  touch "$RUNNER_TEMP/instrumented-summary-written" || true
fi

FINAL_EXIT=$GRADLE_EXIT
if [ "$FINAL_EXIT" -eq 0 ] && [ "$SUMMARY_EXIT" -eq 2 ]; then
  echo "ERROR: Expected > 0 executed instrumented tests in both :app and :feature." >&2
  FINAL_EXIT=1
elif [ "$FINAL_EXIT" -eq 0 ] && [ "$SUMMARY_EXIT" -ne 0 ]; then
  echo "ERROR: Failed to parse instrumented test XML summary (exit=$SUMMARY_EXIT)." >&2
  FINAL_EXIT=1
fi

if [ "$FINAL_EXIT" -ne 0 ]; then
  echo "=== Collecting live emulator diagnostics into $DIAG_DIR ==="
  mkdir -p "$DIAG_DIR"
  timeout 20 adb devices -l > "$DIAG_DIR/adb-devices.txt" 2>&1 || true
  timeout 20 adb shell getprop > "$DIAG_DIR/device-props.txt" 2>&1 || true
  timeout 20 adb shell settings list global > "$DIAG_DIR/settings-global.txt" 2>&1 || true
  timeout 20 adb shell dumpsys window displays > "$DIAG_DIR/window-displays.txt" 2>&1 || true
  timeout 20 adb shell dumpsys meminfo > "$DIAG_DIR/meminfo.txt" 2>&1 || true
  timeout 20 adb shell df -h > "$DIAG_DIR/storage.txt" 2>&1 || true
  timeout 30 adb logcat -d -v threadtime '*:E' TestRunner:V AndroidRuntime:V > "$DIAG_DIR/logcat-errors.txt" 2>&1 || true
  timeout 30 adb logcat -d -v threadtime > "$DIAG_DIR/logcat-full.txt" 2>&1 || true
fi

exit "$FINAL_EXIT"
