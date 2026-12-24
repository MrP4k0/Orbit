#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
bt="${BUILD_TOOLS:-${ANDROID_HOME:?}/build-tools/35.0.0}"
jar="$ANDROID_HOME/platforms/android-35/android.jar"
mkdir -p out
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
mkdir "$tmp/classes" "$tmp/dex"
"$bt/aapt2" compile --dir res -o "$tmp/res.zip"
"$bt/aapt2" link -I "$jar" --manifest AndroidManifest.xml --java "$tmp/gen" -o "$tmp/app.apk" "$tmp/res.zip"
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -source 8 -target 8 -bootclasspath "$jar" -classpath "$bt/core-lambda-stubs.jar" -d "$tmp/classes" $(find src "$tmp/gen" -name '*.java')
"$bt/d8" --min-api 31 --lib "$jar" --output "$tmp/dex" $(find "$tmp/classes" -name '*.class')
python3 - "$tmp" <<'PY'
import sys,zipfile
p=sys.argv[1]
with zipfile.ZipFile(p+'/app.apk','a',zipfile.ZIP_DEFLATED) as z:
 z.write(p+'/dex/classes.dex','classes.dex')
PY
"$bt/zipalign" -f 4 "$tmp/app.apk" "$tmp/aligned.apk"
if [[ ! -f out/orbit.jks ]]; then
  (umask 077; keytool -genkeypair -keystore out/orbit.jks -alias orbit -storepass:env ORBIT_PASS -keypass:env ORBIT_PASS -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=Orbit Local")
fi
"$bt/apksigner" sign --ks out/orbit.jks --ks-pass env:ORBIT_PASS --out out/Orbit.apk "$tmp/aligned.apk"
"$bt/apksigner" verify --verbose out/Orbit.apk
