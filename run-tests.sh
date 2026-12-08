#!/bin/bash
# Jalankan uji offline C-Kom Monitor di JVM (tanpa jaringan/device).
# Kompilasi ulang src + shim org.json + TestOffline, lalu jalankan.
set -e
cd "$(dirname "$0")"
export JAVA_HOME="${JAVA_HOME:-$HOME/jdk17}"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/sdk}"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/build-tools/34.0.0:$PATH"
AJ="$ANDROID_HOME/platforms/android-34/android.jar"

# R.java dibutuhkan untuk mengompilasi src (referensi R.layout dsb.).
# Dihasilkan aapt2 link bila belum ada (build.sh juga membuatnya).
if [ ! -f gen/id/ckom/monitor/R.java ]; then
  echo "== R.java belum ada, dibuat dengan aapt2 link =="
  mkdir -p gen out
  aapt2 compile --dir res -o out/res.zip
  aapt2 link -o out/app-unsigned.apk \
    -I "$AJ" --manifest AndroidManifest.xml --java gen \
    --min-sdk-version 24 --target-sdk-version 34 out/res.zip
fi

rm -rf test-classes
mkdir -p test-classes
find src gen test/org test/TestOffline.java -name '*.java' > /tmp/ckom-test-sources.txt
javac --release 8 -nowarn -encoding UTF-8 -cp "$AJ" -d test-classes @/tmp/ckom-test-sources.txt
java -cp "test-classes:$AJ" id.ckom.monitor.TestOffline
