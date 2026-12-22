#!/usr/bin/env bash
# Build manuale dell'APK firmato senza Gradle (utile su macchine con poca RAM).
# Richiede: JDK 17 (JAVA_HOME), Android SDK con platform 34 e build-tools 34 (ANDROID_HOME),
# keystore di release (KEYSTORE_PATH, KEYSTORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD).
set -euo pipefail
cd "$(dirname "$0")"
: "${JAVA_HOME:?Imposta JAVA_HOME (JDK 17)}"
: "${ANDROID_HOME:?Imposta ANDROID_HOME (Android SDK)}"
export PATH="$JAVA_HOME/bin:$PATH"
BT="$ANDROID_HOME/build-tools/34.0.0"
ANDROID_JAR="$ANDROID_HOME/platforms/android-34/android.jar"
VERSION_NAME="${VERSION_NAME:-1.6.0}"
VERSION_CODE="${VERSION_CODE:-17}"
OUT="${OUT:-PercorsoPeso-v${VERSION_NAME}.apk}"
WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

mkdir -p "$WORK/gen/it/alfredo/wegovytracker" "$WORK/classes"
cat > "$WORK/gen/it/alfredo/wegovytracker/BuildConfig.java" <<JAVA
package it.alfredo.wegovytracker;
public final class BuildConfig {
    public static final String VERSION_NAME = "$VERSION_NAME";
    public static final int VERSION_CODE = $VERSION_CODE;
}
JAVA

# aapt2 manuale richiede l'attributo package (Gradle lo ricava dal namespace)
sed 's|<manifest |<manifest package="it.alfredo.wegovytracker" |' app/src/main/AndroidManifest.xml > "$WORK/AndroidManifest.xml"
"$BT/aapt2" compile --dir app/src/main/res -o "$WORK/res.zip"
"$BT/aapt2" link -o "$WORK/unsigned.apk" -I "$ANDROID_JAR" \
  --manifest "$WORK/AndroidManifest.xml" \
  --java "$WORK/gen" \
  -A app/src/main/assets \
  --version-code "$VERSION_CODE" --version-name "$VERSION_NAME" \
  --min-sdk-version 26 --target-sdk-version 34 \
  "$WORK/res.zip"

find app/src/main/java "$WORK/gen" -name '*.java' > "$WORK/sources.txt"
"$JAVA_HOME/bin/javac" -encoding UTF-8 -source 11 -target 11 \
  -cp "$ANDROID_JAR" \
  -d "$WORK/classes" @"$WORK/sources.txt"

"$BT/d8" --release --lib "$ANDROID_JAR" --min-api 26 --output "$WORK" \
  $(find "$WORK/classes" -name '*.class')
cd "$WORK" && zip -q unsigned.apk classes.dex && cd - >/dev/null
"$BT/zipalign" -f 4 "$WORK/unsigned.apk" "$WORK/aligned.apk"
"$BT/apksigner" sign \
  --ks "${KEYSTORE_PATH:?}" --ks-pass "pass:${KEYSTORE_PASSWORD:?}" \
  --ks-key-alias "${KEY_ALIAS:-percorso-peso}" --key-pass "pass:${KEY_PASSWORD:-$KEYSTORE_PASSWORD}" \
  --out "$OUT" "$WORK/aligned.apk"
"$BT/apksigner" verify --print-certs "$OUT"
echo "APK creato: $OUT"
