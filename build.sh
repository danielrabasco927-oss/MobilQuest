#!/bin/sh
# Compila MOBILE QUEST (APK de depuracion) con las herramientas Android de Ubuntu:
# apt-get install aapt apksigner zipalign dalvik-exchange android-sdk-platform-23
set -e
cd "$(dirname "$0")"
JAR=/usr/lib/android-sdk/platforms/android-23/android.jar
rm -rf build && mkdir -p build/classes build/test
javac -nowarn --release 8 -d build/test src/com/mobilequest/core/HeadMath.java src/com/mobilequest/core/Panel.java src/com/mobilequest/core/GazeSelector.java src/com/mobilequest/core/VWindow.java src/com/mobilequest/core/Countdown.java src/com/mobilequest/core/HandGestures.java src/com/mobilequest/core/Library.java src/com/mobilequest/core/TargetGame.java src/com/mobilequest/core/SceneObject.java src/com/mobilequest/core/Controls.java src/com/mobilequest/core/Focus.java src/com/mobilequest/core/Performance.java src/com/mobilequest/core/BlockWorld.java src/com/mobilequest/core/TagGame.java src/com/mobilequest/core/Arcade.java src/com/mobilequest/core/Net.java src/com/mobilequest/core/Session.java src/com/mobilequest/core/OneEuro.java test/CoreTest.java
java -cp build/test CoreTest
javac -nowarn -source 8 -target 8 -encoding utf-8 -bootclasspath $JAR -d build/classes $(find src -name '*.java')
dalvik-exchange --dex --output=build/classes.dex build/classes
aapt package -f -M AndroidManifest.xml -S res -A assets -I $JAR -F build/unsigned.apk
(cd build && aapt add unsigned.apk classes.dex >/dev/null)
zipalign -f 4 build/unsigned.apk build/aligned.apk
[ -f debug.keystore ] || keytool -genkeypair -keystore debug.keystore -storepass android -keypass android \
  -alias debug -keyalg RSA -keysize 2048 -validity 10000 -dname CN=MobileQuestDebug
apksigner sign --ks debug.keystore --ks-pass pass:android --out build/MobileQuest-debug.apk build/aligned.apk
apksigner verify build/MobileQuest-debug.apk
echo OK build/MobileQuest-debug.apk
