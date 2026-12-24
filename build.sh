#!/bin/sh
# Ubuntu: apt install aapt zipalign apksigner android-sdk-platform-23 dalvik-exchange default-jdk-headless
set -e
JAR=/usr/lib/android-sdk/platforms/android-23/android.jar
rm -rf out && mkdir -p out/gen out/obj
aapt package -f -m -J out/gen -M AndroidManifest.xml -S res -I $JAR
javac -source 8 -target 8 -classpath $JAR -d out/obj src/vn/demo/tingting/*.java out/gen/vn/demo/tingting/R.java
dalvik-exchange --dex --output=out/classes.dex out/obj
aapt package -f -0 arsc -M AndroidManifest.xml -S res -A assets -I $JAR -F out/u.apk
(cd out && aapt add u.apk classes.dex >/dev/null)
zipalign -f 4 out/u.apk out/a.apk
[ -f tingting.keystore ] || keytool -genkeypair -keystore tingting.keystore -storepass tingting123 -keypass tingting123 -alias t -keyalg RSA -validity 9000 -dname CN=TingTing
apksigner sign --ks tingting.keystore --ks-pass pass:tingting123 --out TingTing.apk out/a.apk
