#!/bin/sh
# Run by the workflow while the emulator is up. Results land in ./testbilder.
set -e
gradle assembleDebug assembleDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w de.entenmedia.kochbuch.test/androidx.test.runner.AndroidJUnitRunner | tee instrument.log
mkdir -p testbilder
for f in $(adb shell run-as de.entenmedia.kochbuch ls files | tr -d '\r' | grep -E 'png$|pdf$'); do
  adb exec-out run-as de.entenmedia.kochbuch cat "files/$f" > "testbilder/$f"
done
grep -q "^OK (" instrument.log
