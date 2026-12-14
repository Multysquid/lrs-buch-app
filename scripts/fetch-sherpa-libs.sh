#!/usr/bin/env bash
# Lädt die nativen sherpa-onnx-Bibliotheken (Vorlese-Engine) nach app/src/main/jniLibs.
# Wird von GitHub Actions vor dem Bauen ausgeführt; lokal einmal vor dem ersten Build starten.
set -euo pipefail
VERSION="v1.12.21"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
DEST="$ROOT/app/src/main/jniLibs"
if [ -f "$DEST/arm64-v8a/libsherpa-onnx-jni.so" ]; then
  echo "sherpa-onnx-Bibliotheken bereits vorhanden."
  exit 0
fi
TMP="$(mktemp -d)"
curl -sSfL -o "$TMP/libs.tar.bz2" \
  "https://github.com/k2-fsa/sherpa-onnx/releases/download/$VERSION/sherpa-onnx-$VERSION-android.tar.bz2"
tar xjf "$TMP/libs.tar.bz2" -C "$TMP"
for abi in arm64-v8a armeabi-v7a; do
  mkdir -p "$DEST/$abi"
  cp "$TMP/jniLibs/$abi/libsherpa-onnx-jni.so" "$TMP/jniLibs/$abi/libonnxruntime.so" "$DEST/$abi/"
done
rm -rf "$TMP"
echo "sherpa-onnx $VERSION nach $DEST kopiert."
