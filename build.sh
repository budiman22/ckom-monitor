#!/bin/bash
# Build manual C-Kom Monitor (tanpa Gradle):
#   aapt2 compile -> aapt2 link -> javac -> d8 -> zipalign -> apksigner
set -e
cd "$(dirname "$0")"

export JAVA_HOME="${JAVA_HOME:-$HOME/jdk17}"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/sdk}"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/build-tools/34.0.0:$ANDROID_HOME/platform-tools:$PATH"

APK_OUT="C-Kom-Monitor.apk"

echo "== bersih-bersih =="
rm -rf out classes dexout gen "$APK_OUT"
mkdir -p out classes dexout gen

echo "== aapt2 compile (res) =="
aapt2 compile --dir res -o out/res.zip

echo "== aapt2 link (APK dasar + R.java) =="
aapt2 link -o out/app-unsigned.apk \
  -I "$ANDROID_HOME/platforms/android-34/android.jar" \
  --manifest AndroidManifest.xml \
  --java gen \
  --min-sdk-version 24 --target-sdk-version 34 \
  out/res.zip

echo "== javac =="
find src gen -name '*.java' > out/sources.txt
javac --release 8 -nowarn -encoding UTF-8 \
  -cp "$ANDROID_HOME/platforms/android-34/android.jar" \
  -d classes @out/sources.txt

echo "== jar classes =="
jar --create --file out/classes.jar -C classes .

echo "== d8 (dex) =="
d8 --release --lib "$ANDROID_HOME/platforms/android-34/android.jar" \
  --output dexout out/classes.jar

echo "== tambah classes.dex ke APK =="
python3 - <<'PYEOF'
import zipfile
with zipfile.ZipFile('out/app-unsigned.apk', 'a') as z:
    z.write('dexout/classes.dex', 'classes.dex')
PYEOF

echo "== zipalign =="
zipalign -f 4 out/app-unsigned.apk out/app-aligned.apk

echo "== apksigner sign =="
# Keystore release TIDAK disimpan di folder ini (supaya tidak masuk repo).
# build.sh memakai keystore yang sama dengan proyek C-Kom Monitor pribadi,
# di ~/workspace/ckom-monitor/keystore/ — ubah KEYSTORE_DIR bila keystore
# Anda ada di tempat lain.
KEYSTORE_DIR="${KEYSTORE_DIR:-$HOME/workspace/ckom-monitor/keystore}"
KS_PASS=$(grep '^Password:' "$KEYSTORE_DIR/README.txt" | sed 's/^Password: *//')
export KS_PASS
apksigner sign \
  --ks "$KEYSTORE_DIR/ckom-release.keystore" \
  --ks-pass env:KS_PASS --key-pass env:KS_PASS \
  --v1-signing-enabled true \
  --out "$APK_OUT" out/app-aligned.apk
unset KS_PASS

echo "== verifikasi =="
apksigner verify --verbose "$APK_OUT"
ls -la "$APK_OUT"
echo "BUILD SELESAI: $APK_OUT"
