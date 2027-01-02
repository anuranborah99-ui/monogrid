#!/bin/bash
# Builds the signed APK with stock Debian/Ubuntu tools:
#   apt install aapt dalvik-exchange apksigner zipalign default-jdk-headless
# ANDROID_JAR: android.jar for API 33+ used to compile. LINK_JAR: framework used by aapt2 (may be the same file).
# KEYSTORE / KEYPASS: signing key. Updates only install over the old app when signed with the same key.
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_JAR:?}" "${KEYSTORE:?}" "${KEYPASS:?}"
LINK_JAR="${LINK_JAR:-$ANDROID_JAR}"
B=build; rm -rf $B; mkdir -p $B/cls $B/dex $B/assets; cp THIRD-PARTY-NOTICES.txt $B/assets/
aapt2 compile --dir res -o $B/res.zip
aapt2 link -o $B/base.apk -I "$LINK_JAR" --manifest AndroidManifest.xml -A $B/assets \
  --min-sdk-version 29 --target-sdk-version 36 $B/res.zip
javac -nowarn --release 8 -Xlint:-options -cp "$ANDROID_JAR" -d $B/cls src/app/monogrid/*.java 2> $B/javac.log || { cat $B/javac.log; exit 1; }
dalvik-exchange --dex --min-sdk-version=29 --output=$B/dex/classes.dex $B/cls
cp $B/base.apk $B/unsigned.apk
(cd $B/dex && zip -q -X ../unsigned.apk classes.dex)
zipalign -f 4 $B/unsigned.apk $B/aligned.apk
apksigner sign --ks "$KEYSTORE" --ks-pass env:KEYPASS --out $B/Monogrid.apk $B/aligned.apk
apksigner verify --verbose --min-sdk-version 29 $B/Monogrid.apk | head -5
ls -l $B/Monogrid.apk
