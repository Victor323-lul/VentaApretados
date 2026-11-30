#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
SDK_DIR="${ANDROID_SDK_ROOT:-/home/victor/.gemini/antigravity/brain/500ea0f5-bc53-44c4-a2c9-16cc57add7fe/scratch/android-sdk}"
BUILD_TOOLS="$SDK_DIR/build-tools/35.0.0"
ANDROID_JAR="$SDK_DIR/platforms/android-34/android.jar"

WORK_DIR="${TMP_BUILD_DIR:-$HOME/.cache/heladeria_apk_build}"
rm -rf "$WORK_DIR"
mkdir -p "$WORK_DIR/gen" "$WORK_DIR/classes" "$WORK_DIR/dex" "$PROJECT_DIR/dist"

echo "[1/6] Compilando recursos Android con aapt2..."
"$BUILD_TOOLS/aapt2" compile --dir "$PROJECT_DIR/android/res" -o "$WORK_DIR/res.zip"

"$BUILD_TOOLS/aapt2" link \
  -I "$ANDROID_JAR" \
  --manifest "$PROJECT_DIR/android/AndroidManifest.xml" \
  --java "$WORK_DIR/gen" \
  -o "$WORK_DIR/unsigned_base.apk" \
  "$WORK_DIR/res.zip"

echo "[2/6] Compilando código Java (dominio + persistencia + negocio + UI Android)..."
if command -v javac >/dev/null 2>&1; then
  javac --release 11 -encoding UTF-8 -cp "$ANDROID_JAR" -d "$WORK_DIR/classes" \
    "$PROJECT_DIR"/src/dominio/*.java \
    "$PROJECT_DIR"/src/persistencia/*.java \
    "$PROJECT_DIR"/src/bussiness/*.java \
    "$PROJECT_DIR"/android/src/heladeria/android/*.java \
    $(find "$WORK_DIR/gen" -name "*.java")
else
  flatpak run --filesystem=host --command=/app/jdk/bin/javac org.apache.netbeans \
    --release 11 -encoding UTF-8 -cp "$ANDROID_JAR" -d "$WORK_DIR/classes" \
    "$PROJECT_DIR"/src/dominio/*.java \
    "$PROJECT_DIR"/src/persistencia/*.java \
    "$PROJECT_DIR"/src/bussiness/*.java \
    "$PROJECT_DIR"/android/src/heladeria/android/*.java \
    $(find "$WORK_DIR/gen" -name "*.java")
fi

echo "[3/6] Convirtiendo bytecode a Dalvik/ART DEX con d8..."
"$BUILD_TOOLS/d8" \
  --lib "$ANDROID_JAR" \
  --min-api 26 \
  --output "$WORK_DIR/dex" \
  $(find "$WORK_DIR/classes" -name "*.class")

echo "[4/6] Empaquetando classes.dex dentro del APK..."
cp "$WORK_DIR/unsigned_base.apk" "$WORK_DIR/unsigned.apk"
python3 - "$WORK_DIR/unsigned.apk" "$WORK_DIR/dex/classes.dex" <<'PY'
import sys, zipfile
apk_path, dex_path = sys.argv[1], sys.argv[2]
with zipfile.ZipFile(apk_path, 'a', compression=zipfile.ZIP_DEFLATED) as zf:
    zf.write(dex_path, arcname='classes.dex')
PY

echo "[5/6] Alineando APK con zipalign..."
"$BUILD_TOOLS/zipalign" -p -f 4 "$WORK_DIR/unsigned.apk" "$WORK_DIR/aligned.apk"

KEYSTORE="$WORK_DIR/heladeria_release.jks"
keytool -genkeypair \
  -keystore "$KEYSTORE" \
  -storepass "heladeria123" \
  -keypass "heladeria123" \
  -alias "heladeria" \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000 \
  -dname "CN=Heladeria Lorena, OU=Ventas, O=Heladeria Lorena, L=SanJose, S=SJ, C=CR" >/dev/null 2>&1

OUT_APK="$PROJECT_DIR/dist/HeladeriaLorena.apk"
echo "[6/6] Firmando APK (v1 + v2 + v3) con apksigner..."
"$BUILD_TOOLS/apksigner" sign \
  --ks "$KEYSTORE" \
  --ks-key-alias "heladeria" \
  --ks-pass pass:heladeria123 \
  --key-pass pass:heladeria123 \
  --out "$OUT_APK" \
  "$WORK_DIR/aligned.apk"

"$BUILD_TOOLS/apksigner" verify --verbose "$OUT_APK"
echo "APK generado exitosamente en: $OUT_APK"
