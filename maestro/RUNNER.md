# Device setup for the pinqloq task runner

The sample app (`sample/composeApp`) is the device target for deveng-core-kmp. It needs no sign-in and no test account.

- Android app id: `io.deveng.core.androidApp`. Build: `./gradlew :sample:composeApp:assembleDebug`; the APK lands in `sample/composeApp/build/outputs/apk/debug/`.
- Emulator: AVD `Medium_Phone`, cold boot is fine. Install with `adb install -r <apk>`.
- Run a flow: `maestro --device <id> test maestro/motion/reveal.yaml --test-output-dir build/maestro/android`.
- The reveal flow clears the app state, opens the motion demo from the main list and drives pop, flip and count-up.
- iOS: the simulator app is built with `xcodebuild -project sample/iosApp/iosApp.xcodeproj -scheme iosApp -sdk iphonesimulator`; its bundle id is `io.pinqponq.chat.iosApp`. Pass it to a flow that reads `APP_ID` with `-e APP_ID=io.pinqponq.chat.iosApp -e PLATFORM=ios`.
- `platformconfig/operating-system-version.yaml` needs `-e EXPECTED_OPERATING_SYSTEM_VERSION=<version>`: on Android the output of `adb shell getprop ro.build.version.release`, on iOS the simulator runtime version (for example `26.0`).

## Video trim (`maestro/videotrim/`)

- `trim.yaml` moves the handles, plays, seeks and trims; `size-limit.yaml` trims a long video to 2 MB; `cancel-and-background.yaml` cancels, then trims while the app is in the background. Run them with `-e APP_ID=<app id> -e VIDEO="<label>"`.
- `VIDEO` is a regular expression for the label the system picker gives the video. Android: `Video taken on .* with duration 15:00`. iOS: `Video, fifteen minutes.*`.
- The videos are not in the repository. Make them with ffmpeg: a 60 second H.264 video for `trim.yaml`, a 15 minute one above 1 GB for the other two, and a rotated HEVC HLG video with a recording time for HDR. Add them with `adb push` to `/sdcard/Movies` (then scan the file) or `xcrun simctl addmedia`.
- The Android emulator has no decoder for 10-bit HEVC, so test HDR on a real phone or on the iOS simulator.
- The two-finger zoom is not in a flow, because Maestro has no pinch.
