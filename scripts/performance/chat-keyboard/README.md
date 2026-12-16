# Chat keyboard performance before and after re-recent

This directory measures the real `main_standard` → `ChatPage` → `ChatInputArea`, does not replace the chat UI, the input box, the message list, or the keyboard animation. The fixed stand-alone application ID is `com.clawbot.ai.keyboardperf`. Before starting the probe, check the name of the Android process, the installer checks application ID, native debuggable, AOT `libapp.so` and rejects JIT `kernel_blob.bin`. Do not read or export databases for formal applications, and do not send messages.

The default is the **Flutter Profile AOT + native debug** measurement, not the full production release. `--mode debug` can build and verify **Flutter JIT Debug** to match the actual installation of Debug applications; The results of the two modes must be reported separately and cannot be combined into a set of performance numbers. The init script disables development Provider bootstrap and empties the relevant development credentials field. Normal application initialization will still run; the standalone package only skips its own welcome page.

## Freezing and construction

Use the actual Flutter SDK and JDK 21 of the project. The following steps do not access the device:

```sh
BENCH=scripts/performance/chat-keyboard
OUT=build/performance/chat-keyboard/run-20261029
export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home
DART=/Users/ocean/.local/share/flutter/3.47.2/bin/cache/dart-sdk/bin/dart
python3 "$BENCH/prepare.py" --output "$OUT" --baseline HEAD
python3 "$BENCH/build.py" --output "$OUT" --variant baseline
python3 "$BENCH/build.py" --output "$OUT" --variant after
```

`prepare.py` requires a new Git-ignored output directory. baseline Exports the specified Git commit of `ui/lib`, after copying the current `ui/lib`; both are injected with the same probe. `keyboard-perf.json` Saves the commit number, each Dart file with the probe of SHA-256. There are no coverages of workspace entrances, temporary branching, or hidden production changes. Dependence, pubspec, assets/shaders, and native checkout share the current environment, so this comparison is only suitable for this task with only Flutter lib behavior change, and cannot be used to claim a different native/resource/dependent version. `package_config.json`'s `ui` points to their respective snapshots, and Gradle `:flutter` source also points to the corresponding snapshot. The reserved `baseline/keyboardperf.apk` and `after/keyboardperf.apk` are not overwritten by the next build.

When supplementing with the same mode JIT comparison, reuse the frozen source code and probe:

```sh
python3 "$BENCH/build.py" --output "$OUT" --variant baseline --mode debug
python3 "$BENCH/build.py" --output "$OUT" --variant after --mode debug
```

The products are `baseline/keyboardperf-debug.apk` and `after/keyboardperf-debug.apk`, and SHA-256 is located in the corresponding directory of `apk-debug-sha256.txt`, which does not cover the Profile AOT product. The installation must transmit `--mode debug --apk .../keyboardperf-debug.apk` at the same time, and the driver must also transmit `--mode debug --variant baseline|after` and use independent result labels, such as `baseline_debug`. The installer verifies that the Debug contains `kernel_blob.bin` and does not contain AOT `libapp.so`; drive check mode and hash. Both modes disable development bootstrap in separate packages and empty the same development credentials field.

## Installation and sampling

Only perform on authorized equipment. Restart the standalone package and connect to the VM each time you switch APK. Install the retention of separate package synthesis data, using the same data set before and after; do not clear any application data.

```sh
python3 "$BENCH/install.py" --device "$DEVICE" --output "$OUT" \
  --apk "$OUT/baseline/keyboardperf.apk" \
  --apkanalyzer "$ANDROID_SDK_ROOT/cmdline-tools/latest/bin/apkanalyzer"
adb -s "$DEVICE" shell am force-stop com.clawbot.ai.keyboardperf
adb -s "$DEVICE" shell am start -W \
  -n com.clawbot.ai.keyboardperf/com.clawbot.ai.activity.MainActivity
python3 "$BENCH/connect.py" --device "$DEVICE" --output "$OUT"
"$DART" --packages=ui/.dart_tool/package_config.json "$BENCH/driver.dart" \
  --device "$DEVICE" --output "$OUT" --label baseline --samples 10 --warmups 2
```

Change APK to `after/keyboardperf.apk`, label to `after`, and repeat the installation/start/connection/sampling. Time allows the back-up baseline, using `--label baseline_repeat`, to check the device's thermal state or load drift. Each set of sampling before and after recording the device battery temperature, thermal status, input method and display refresh configuration; do not operate the phone at the same time. The driver checks the independent package before each touch is still in the foreground, and the exit is cut to other applications. Return to the front page of the independent package.

Both scenarios are opened by real routes:

- `empty`:ClawBot Agent New session, no message.
- `history`: Pure chat session, the first time in a separate package to generate a fixed 200 synthetic messages, through the existing
  `ConversationService` / `ConversationHistoryService` Save and reopen again. Use the real `ChatMessageList.onLoadMore` to load page by page, confirming that `messages.length == 200` is sampled.

The original UI automatically focuses when preparing for a new session, and then the probe closes the keyboard, so all the data belongs to **warm keyboard**, which cannot be called the first cold start input method. The default preheating is done twice for each scene, and does not count towards summary. Each formal measurement first closes the keyboard/clearing the focus, and then uses the real `adb shell input tap` to click the center coordinate obtained by the probe from `TextField` RenderBox. It is not possible to use `requestFocus()` instead of the touched.

Single-step diagnosis is available `--params` Call `prepareScenario`,`startCapture`,`result`,`hide`,`home`:

```sh
"$DART" --packages=ui/.dart_tool/package_config.json "$BENCH/driver.dart" \
  --device "$DEVICE" --output "$OUT" \
  --params '{"op":"prepareScenario","scenario":"history"}'
```

## Data caliber

`driver.dart` Saves each time the original focus/IME inset time series, Flutter `FrameTiming`, and scene state. After touching, keep the 1600 ms observation window for the animation and Profile `FrameTiming` batch callback delivery; aggregation uses only frames that start within **800 ms** after receiving PointerDown. The time to wait for the VM and ADB does not count towards the window. Touchless, non-focusless, unrecognited inset, unfinished stable confirmation, or end-time keyboard hiding are all considered invalid and do not count as zero time-consuming.

```sh
python3 "$BENCH/summarize.py" "$OUT/baseline-results.json" \
  "$OUT/after-results.json" > "$OUT/summary.json"
python3 "$BENCH/connect.py" --device "$DEVICE" --output "$OUT" --disconnect
```

- `focusMs`:Flutter Receive PointerDown to FocusNode to become focused.
- `firstInsetMs`: to the first observation of non-zero keyboard inset.
- `firstFinalInsetMs`: The time when the final inset height first appeared in the original sequence.
- `lastInsetMs`: The last time a metrics with a positive inset is called back; it may contain highly invariant calls.
- `stableConfirmedMs`: Wait for a stable confirmation of 120 ms after the last metrics, **Not the length of the animation**..
- `firstFrameBuildStartMs`: The first build of the recorded frame after touch begins, **Not the screen time**..
- `buildUs` / `rasterUs` / `totalUs`: Flutter UI, raster and frame total span, independent statistics.
  The aggregate saves the distribution of each round of P95 and the combined distribution of all frames, avoiding the higher round weight of the frame-multipletion resulting only by combining frames. `perSampleFrameSumMs` also reported the cumulative value distribution for each round of build/raster/total in the same 800 ms window, and `perSampleFrameCount` and `frameSamples` to retain the number of frames and cumulative values per round. They are the sum of the observed Flutter frame stage, **Not CPU time**., and different stages may overlap, which cannot be added to the wall clock. Changes in the number of frames before and after or the proportion of cheap tail frames will affect P95; when evaluating at the same time, you can see the fixed window cumulative build time, the number of frames per round, and `firstFinalInsetMs`, and cannot be improved by claiming that the input method is improved by the P95 drop alone. The proportion of 8.333/16.667 ms threshold is only used for comparison, and does not claim the actual FPS according to this. If any `firstFinalInsetMs` / `lastInsetMs` reaches 800 ms, the aggregate `framesWindowPotentiallyTruncated` will mark the group; at this time, the window cannot be called to cover the full animation.

PointerDown's benchmark is Flutter to receive a callback moment for an event; the original Android/engine pointer timestamp is also retained, but does not check the clock benchmark and does not interpret the difference between the two as system input delay. `display.refreshRate` is a report value that does not guarantee the actual vsync interval for each frame. The show→shown of the system `ImeTracker` can be used as an independent bypass and cannot be mixed with the same indicator as Dart tap→inset. VM addresses and access tokens are only stored in `vm-connection-private.json` of mode 0600 and do not print to the result. Embedded installation of each result APK SHA-256,probe SHA-256 and baseline submission numbers. The driver checks the installation record with the retained variant APK hash; `--label baseline_repeat` automatically uses baseline check, and other custom labels can be explicitly selected by `--variant baseline|after`.
