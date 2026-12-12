#!/bin/bash
# Compila o Arch Launcher sem Gradle: aapt2 + javac + d8 + apksigner. Saída: exemplos/arch/out/arch-launcher.apk
set -e
cd "$(dirname "$0")"
# precisa de JDK 17+ no PATH (ou JAVA_HOME) e do Android SDK (build-tools 36, platform android-36)
JAVAC=${JAVA_HOME:+$JAVA_HOME/bin/}javac
SDK=${ANDROID_HOME:-$HOME/Android/Sdk}; BT=$SDK/build-tools/36.0.0; JAR=$SDK/platforms/android-36/android.jar
rm -rf out && mkdir -p out/gen out/classes
$BT/aapt2 compile --dir res -o out/res.zip
$BT/aapt2 link out/res.zip -I $JAR --manifest AndroidManifest.xml --java out/gen -o out/base.apk
$JAVAC --release 17 -nowarn -cp $JAR -d out/classes $(find src out/gen -name '*.java')
$BT/d8 --release --lib $JAR --min-api 28 --output out $(find out/classes -name '*.class')
(cd out && zip -q base.apk classes.dex)
$BT/zipalign -f 4 out/base.apk out/alinhado.apk
KS=$HOME/.android/debug.keystore
[ -f $KS ] || keytool -genkeypair -keystore $KS -storepass android -keypass android -alias androiddebugkey -keyalg RSA -validity 10000 -dname "CN=Android Debug" >/dev/null
$BT/apksigner sign --ks $KS --ks-pass pass:android --out out/arch-launcher.apk out/alinhado.apk
echo "ok: out/arch-launcher.apk"
