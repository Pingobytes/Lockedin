#!/usr/bin/env bash
# Packs the APK tighter, then aligns and signs it again with the same key.
# Usage: squeeze.sh in.apk out.apk keystore alias   (the password is in KEYSTORE_PASSWORD)
# If a step fails, out.apk is the APK that Gradle made.
set -u
in=$(realpath "$1"); out=$(realpath -m "$2"); ks=$(realpath "$3"); alias=$4
cp "$in" "$out"
tools=$(ls -d "${ANDROID_HOME:-$ANDROID_SDK_ROOT}"/build-tools/* | sort -V | tail -1)
work=$(mktemp -d); trap 'rm -rf "$work"' EXIT
# The result is read after the group: inside "( ... ) && ..." bash ignores set -e, and a failed check would pass.
(
  set -e
  mkdir "$work/x"; cd "$work/x"
  unzip -q "$in"
  # Android maps some files straight from the APK, so a file that was stored stays stored.
  unzip -v "$in" | awk '$2 == "Stored" && $1 > 0 {print $8}' > ../stored
  unzip -v "$in" | awk '$2 ~ /^Defl/ {print $8}' > ../packed
  7z a -tzip -mx=9 -mfb=258 -mpass=15 -bso0 -bsp0 ../new.zip @../packed
  7z a -tzip -mx=0 -bso0 -bsp0 ../new.zip @../stored
  "$tools/zipalign" -p 4 ../new.zip ../new.apk
  "$tools/apksigner" sign --ks "$ks" --ks-key-alias "$alias" --ks-pass env:KEYSTORE_PASSWORD --min-sdk-version 26 --v1-signing-enabled false --v2-signing-enabled true --v3-signing-enabled false ../new.apk
  "$tools/apksigner" verify --min-sdk-version 26 ../new.apk
  # The same files with the same content, and nothing else.
  diff <(unzip -v "$in" | awk 'NF == 8 && $7 ~ /^[0-9a-f]{8}$/ {print $7, $8}' | sort) <(unzip -v ../new.apk | awk 'NF == 8 && $7 ~ /^[0-9a-f]{8}$/ {print $7, $8}' | sort)
  [ "$(stat -c %s ../new.apk)" -lt "$(stat -c %s "$in")" ]
)
if [ $? -eq 0 ] && cp "$work/new.apk" "$out"; then
  echo "Packed: $(stat -c %s "$in") -> $(stat -c %s "$out") bytes"
else
  cp "$in" "$out"
  echo "::warning::The tighter packing did not work. This release has the APK from Gradle."
fi
