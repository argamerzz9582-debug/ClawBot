# Dart / Kotlin Boundary performance recovery

These scripts reuse the diagnostic process of 2026-10-21. They only use fixed stand-alone packets `com.clawbot.ai.boundaryperf`, do not accept other package names, do not read official package data, do not call login, log out, or account queries. The entry checks for its own Android process name before writing to test preferences; the installation script pre-inserves the APK application ID, native debuggable, and the AOT library.

## Building and Data Isolation

Perform in the project root directory, using the project configuration of Flutter/JDK/Android SDK; complete the `cd ui && flutter pub get` first. Python requires 3.9+(`zoneinfo`). Set `FLUTTER_ROOT` to point to the machine Flutter SDK, and the following variables do not contain any real device or account information.

```sh
BENCH=scripts/performance/dart-kotlin-boundary
OUT=build/performance/boundary-replay
DART="$FLUTTER_ROOT/bin/cache/dart-sdk/bin/dart"
python3 "$BENCH/prepare.py" --output "$OUT"

./gradlew --no-daemon -I "$PWD/$OUT/profile.init.gradle" \
  :app:assembleDevelopStandardProfile -Ptarget="$PWD/$OUT/profile_main.dart"

python3 "$BENCH/install.py" --device "$DEVICE" --output "$OUT" \
  --apk app/build/outputs/apk/developStandard/profile/app-develop-standard-profile.apk \
  --apkanalyzer "$ANDROID_SDK_ROOT/cmdline-tools/latest/bin/apkanalyzer"
adb -s "$DEVICE" shell am start -W \
  -n com.clawbot.ai.boundaryperf/com.clawbot.ai.activity.MainActivity
python3 "$BENCH/seed.py" --device "$DEVICE" --output "$OUT"
```

`DEVICE` must be explicitly set by the caller to the ADB identifier of the authorized device; there is no default device. `--output` must be a new empty directory that is ignored by Git in the current checkout. The preparation script is written to only the template and reference implementation in this directory, without modifying the production entry, switching the Git branch, building APK, or operating the device. References Office/Token Dart Documents adopted `git show c6aa104947fc2cd75d4fedcc31e162c8256ce8de:...` Export, submit number and content SHA-256 Credited `boundary-perf.json`;The complete old implementation does not add version control to these scripts.

where Flutter is **Profile AOT**, the Android layer inherits the **native debug** configuration and allows `run-as`, without R8 compression. init script Disables development provider to automatically initialize and empty the relevant build credential field. The installation script rejects the formal package, JIT debug APK and non-debugging APK; do not empty any installed application data. After the new installation, start the application to create an empty standalone Room library. The probe skips the test package's own welcome page and opens the track page after normal application initialization; other normal initialization work will still run.

The seed script requires that both the `conversations` and `token_usage_records` tables of the separate package be empty. The existing record is found to be exited and does not replace the record. It generates the default 10,000 synthetic sessions, 100,000 synthetic Token data, and three OOXML parse containers with only generated text. Containers are used for existing parser stress tests and do not represent production documents that contain complete Office application metadata. It uses the actual inserted session ID, the device time zone and the device day zero; date, quantity, and document hash are written to `dataset.json`. No backend account, Provider API key, real conversation, or real document is required.

## Compare old paths with new paths on the same data set

```sh
python3 "$BENCH/connect.py" --device "$DEVICE" --output "$OUT"

"$DART" --packages=ui/.dart_tool/package_config.json "$BENCH/driver.dart" \
  --output "$OUT" --params '{"op":"stats","native":"false","n":"12"}' > "$OUT/stats-legacy.json"
"$DART" --packages=ui/.dart_tool/package_config.json "$BENCH/driver.dart" \
  --output "$OUT" --params '{"op":"stats","native":"true","n":"12"}' > "$OUT/stats-native.json"

"$DART" --packages=ui/.dart_tool/package_config.json "$BENCH/driver.dart" \
  --output "$OUT" --params '{"op":"office","kind":"office_word","native":"false","n":"8"}' > "$OUT/word-legacy.json"
"$DART" --packages=ui/.dart_tool/package_config.json "$BENCH/driver.dart" \
  --output "$OUT" --params '{"op":"office","kind":"office_word","native":"true","n":"8"}' > "$OUT/word-native.json"

"$DART" --packages=ui/.dart_tool/package_config.json "$BENCH/driver.dart" \
  --output "$OUT" --params '{"op":"transfer"}' > "$OUT/channel-payloads.json"
```

The Office type also supports `office_sheet`, `office_slide`. The entry allows only reading three generative documents in a fixed test package and does not accept any document paths. Two preheatings are discarded each round, with the specified number of retentions; the exception does not record a zero-time sample, and Timer is released in `finally`. driver defaults to 180-second timeout, which can be adjusted by `--timeout-seconds`; the exception returns a non-zero exit code. With `dataset.json`, the driver automatically passes the fixed `todayMs` to each call, avoiding drift across the midnight or back- and after date windows. Empty data validation can be explicitly passed to the same `todayMs` string. Compare before and after `sha256`/complete `summary`, and confirm that `locale` is the same.

`stats` **Call the session service first, then call the Token service**, including old and new paths. This measures the end-to-end time-consuming execution of both service orders; the actual Dashboard two loading parallels, can not be called page open time. The `localSummary` in the new response is used for account switching protection, only removed before the hash of the semantic result is compared. `transfer` can only be called on APK with new channels, and two old queries and two new queries can be performed at the same time, comparing the number of response bytes obtained by `StandardMessageCodec.encodeMessage`; the number of new response bytes retains `localSummary`. This is the volume of the load after coding, not network traffic or coding CPU time; `jsonBytes` is another JSON that indicates volume.

`maxTimerGapMs` from Timer with a cycle of 1 ms on Dart UI isolate, representing the maximum event loop call-back interval during the call. It is affected by scheduling, background work and equipment load, **Not frame time, number of frames lost, or FPS**.

## Activity Start, PSS, and Flutter frame callback

```sh
python3 "$BENCH/cold.py" --device "$DEVICE" --output "$OUT" --label after --samples 7
python3 "$BENCH/connect.py" --device "$DEVICE" --output "$OUT"
"$DART" --packages=ui/.dart_tool/package_config.json "$BENCH/driver.dart" \
  --output "$OUT" --capture-frames --params '{"op":"route"}' > "$OUT/route-frames.json"
python3 "$BENCH/connect.py" --device "$DEVICE" --output "$OUT" --disconnect
```

`cold.py` Each time only the force-stop independent package, collect `am start -W`'s `TotalTime`, wait for a fixed time to read the package PSS, and save the device battery temperature and heat state. `--settle-seconds` defaults to 6. These values are the total PSS of the activity startup metric and fixed observation point, and are not proof of the first screen for interactivity time, peak memory, or memory leaks. cold will restart the process. After restarting, you need to re-use `connect.py`, and the old VM connection is not reuseable.

`--capture-frames` surrounds the specified operation and retains the 1.5 second observation window, and finally always calls `stopFrames`. The output is recorded from Flutter`FrameTiming` (build/raster/total microseconds) and is recorded separately from the Timer gap. `route` only opens the track page, `pop` only exits the current page; no account operation. Collecting single page frames still requires controlling device refresh rate, thermal state, animation, and other foreground activities, and cannot be dedered from a small number of frames to stabilize FPS.

When you need to compare the real changes before and after APK, the same template is built in the independent and clean checkout/worktree. Do not reset workspaces that have not been submitted for modification. Save the old APK, then build the new APK, and then update the same separate package through the installation script `-r`, and retain the same synthetic data and fixed date window; record the output of the installation script each time APK SHA-256The source code submission,Flutter/JDK Version and equipment conditions. Both diagnoses APK are embedded in the old reference implementation, so APK size, cold start, and PSS cannot be directly equivalent to the difference in the official release package.

The VM finds that only the log of the current independent process PID is read and the custom extension is verified. Read all PID logs currently retained; if the VM startup announcement has been retired from the log buffer, it is prompted to manually restart the independent test packet after re-linking without automatically restarting or changing the thermal baseline. Connect JSON to create in the ignored directory with permission `0600`, including this device selection and VM authentication address; the terminal does not print the authentication address. Do not add the file, APK, database, old complete Dart file, device identity, or any real account material to version control. `--disconnect` only removes the workspace to save and matches the forwarding and private connection files of the current explicit device.
