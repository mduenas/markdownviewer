# shellcheck shell=bash
# Release-build guards sourced by scripts/deploy-android.sh. Works with macOS bash 3.2.
#
# 1) gradle_truststore_setup: opt-in, per-run JVM truststore for TLS-intercepting proxies
#    (for example an agent sandbox that sets HTTPS_PROXY + SSL_CERT_FILE). Node and curl
#    honour SSL_CERT_FILE, but the JVM does not, so Gradle tasks such as
#    uploadCrashlyticsMappingFile* fail with "PKIX path building failed".
#    When GRADLE_EXTRA_CA_FILE or SSL_CERT_FILE is set, this copies the JDK cacerts into a
#    mktemp dir under /tmp, imports every certificate from that PEM file, and fills
#    GRADLE_TRUSTSTORE_ARGS with an -Dorg.gradle.jvmargs=... argument pointing at it.
#    Nothing global is changed (JDK cacerts, ~/.gradle, gradle.properties stay untouched).
#    Call release_guards_cleanup (e.g. from an EXIT trap) to delete the temp files.
# 2) require_crashlytics_upload <gradle-log> <task>: succeeds only if the Crashlytics
#    mapping upload task actually executed (or was UP-TO-DATE) in that Gradle run.
#    Set ALLOW_MISSING_CRASHLYTICS_MAPPING=1 to override deliberately.

GRADLE_TRUSTSTORE_ARGS=()
_RELEASE_GUARDS_TMP=()

release_guards_cleanup() {
  local p
  for p in ${_RELEASE_GUARDS_TMP[@]+"${_RELEASE_GUARDS_TMP[@]}"}; do
    [[ -n "$p" && "$p" == /tmp/* ]] && rm -rf "$p"
  done
  _RELEASE_GUARDS_TMP=()
}

release_guards_mktemp_log() {
  local f
  f="$(mktemp /tmp/gradle-release-log.XXXXXX)"
  _RELEASE_GUARDS_TMP+=("$f")
  printf '%s\n' "$f"
}

gradle_truststore_setup() {
  GRADLE_TRUSTSTORE_ARGS=()
  local ca="${GRADLE_EXTRA_CA_FILE:-${SSL_CERT_FILE:-}}"
  local proxy="${HTTPS_PROXY:-${https_proxy:-${HTTP_PROXY:-${http_proxy:-}}}}"
  if [[ -z "$ca" ]]; then
    if [[ -n "$proxy" ]]; then
      echo "WARNING: an HTTP(S) proxy is set but neither GRADLE_EXTRA_CA_FILE nor SSL_CERT_FILE is." >&2
      echo "         If the proxy intercepts TLS, the Crashlytics mapping upload will fail (PKIX)." >&2
    fi
    return 0
  fi
  if [[ ! -f "$ca" ]]; then
    echo "ERROR: CA file not found: $ca" >&2
    return 1
  fi

  local java_home="${JAVA_HOME:-}"
  if [[ -z "$java_home" && -x /usr/libexec/java_home ]]; then
    java_home="$(/usr/libexec/java_home -v 17 2>/dev/null || /usr/libexec/java_home 2>/dev/null || true)"
  fi
  local keytool="$java_home/bin/keytool"
  [[ -x "$keytool" ]] || keytool="$(command -v keytool || true)"
  local src="$java_home/lib/security/cacerts"
  if [[ -z "$keytool" || ! -f "$src" ]]; then
    echo "ERROR: could not find keytool/cacerts for JAVA_HOME='${java_home}'." >&2
    return 1
  fi

  local dir
  dir="$(mktemp -d /tmp/gradle-truststore.XXXXXX)"
  _RELEASE_GUARDS_TMP+=("$dir")
  local store="$dir/cacerts"
  local pass="changeit" # default JDK cacerts store password; not a secret
  cp "$src" "$store"
  chmod u+w "$store"

  awk -v d="$dir" '
    /-----BEGIN CERTIFICATE-----/ { n++; f = sprintf("%s/extra-%04d.pem", d, n) }
    f { print > f }
    /-----END CERTIFICATE-----/ { if (f) close(f); f = "" }
  ' "$ca"

  local count=0 pem
  for pem in "$dir"/extra-*.pem; do
    [[ -f "$pem" ]] || continue
    if "$keytool" -importcert -noprompt -keystore "$store" -storepass "$pass" \
        -alias "per-run-$(basename "$pem" .pem)" -file "$pem" >/dev/null 2>&1; then
      count=$((count + 1))
    fi
  done
  rm -f "$dir"/extra-*.pem
  if [[ "$count" -eq 0 ]]; then
    echo "ERROR: no certificates could be imported from $ca" >&2
    return 1
  fi

  # -Dorg.gradle.jvmargs replaces gradle.properties' value, so carry that value over.
  local base=""
  if [[ -f gradle.properties ]]; then
    base="$(sed -nE 's/^[[:space:]]*org\.gradle\.jvmargs[[:space:]]*=[[:space:]]*(.*)$/\1/p' gradle.properties | tail -1)"
  fi
  GRADLE_TRUSTSTORE_ARGS=("-Dorg.gradle.jvmargs=${base:+$base }-Djavax.net.ssl.trustStore=$store -Djavax.net.ssl.trustStorePassword=$pass")
  echo "Per-run JVM truststore: JDK cacerts + $count cert(s) from $ca (deleted on exit)."
}

require_crashlytics_upload() {
  local log="$1" task="$2" line
  if [[ "${ALLOW_MISSING_CRASHLYTICS_MAPPING:-}" == "1" ]]; then
    echo "WARNING: ALLOW_MISSING_CRASHLYTICS_MAPPING=1, not checking $task." >&2
    return 0
  fi
  line="$(grep -E "^> Task ${task}( |\$)" "$log" | tail -1 || true)"
  if [[ "$line" == "> Task $task" || "$line" == "> Task $task UP-TO-DATE" ]]; then
    echo "Crashlytics mapping upload ran: ${line#> Task }"
    return 0
  fi
  echo "ERROR: Crashlytics mapping upload did not run (${line:-$task was not executed})." >&2
  echo "       Deobfuscated Crashlytics stack traces would be missing for this build." >&2
  echo "       Behind a TLS-intercepting proxy, set GRADLE_EXTRA_CA_FILE (or SSL_CERT_FILE) to its CA," >&2
  echo "       or set ALLOW_MISSING_CRASHLYTICS_MAPPING=1 to override on purpose." >&2
  return 1
}
