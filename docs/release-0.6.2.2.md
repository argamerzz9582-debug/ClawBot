# 0.6.2.2 Release candidate

Android versionName:0.6.2.2;versionCode:14.Ready to enter the pre-release channel of the existing four-segment version number, which has not yet been released.

## Updating the content

- The default empty ring is drawn when the input box context circle is no longer available, and the question mark is no longer displayed; retain real usage and budget semantics. The compatibility verification package has been covered to emulator-5560, and the empty ring, long press and restart inspection pass; the package does not contain a new dependency upgrade for the main line, see [Record](testing/context-ring-zero-2026-09-09.md).

- Fix the prompt to streamline the history confirmation card: give priority to the display of existing allowed/rejected results, and the failure request shows an inoperable statement; requestId internal error is no longer displayed, and no reply is prompted to continue reply. Compatible with the baseline test passed, the current main line and equipment acceptance is still to be executed, see [Record](testing/historical-request-notice-2026-09-09.md).

- Fix the problem of building all the historical rows in the whole group of the home page dialog list, and instead build it according to the visible range; the first-mounted return of 300 history is reduced from 300 lines to less than 30 lines, and the full history can still be accessed on a rolling basis. The device frame rate improves the standby machine measurement.

- ClawBot maintains contextual budgets before each model request, covering current task growth; fix summary input budget, tool schema fixed overhead, and service provider over-limit error recognition. Allowed over-limit recovery is performed up to once in the same task, and the failed request that has started the output is not replayed.
- Large tool results and long history use bounded reading and full file references to reduce the replication of big data in historical recovery, request construction, and interface persistence; retain the original plot input and original history.
- Automatic abstracts wait for the corresponding completed tool records to be saved after submission of checkpoints; fixes an asynchronous history load that overlays real-time replies, snapshots emptied the task identity, and internal service exceptions after waiting for the no-ending issue.
- Consolidate file reading, context thresholds, history and memory recovery for previous local fixes; the ClawBot command menu follows the ability to make actual declarations.
- Fix timed tasks to create identities, delete failed results, update deleted tasks, and disable task restart persistence; terminal sessions with installed skills increase execution and recovery regression.
- Add a unified 40-step context test entry to cover original image reading, continuous long tasks, actual automatic summary, and restart recovery; test data can be re-generated, and old running evidence cannot act as a new test to succeed.

## Verification and Limitations

Historical integration validation is shown in [Integrated record](testing/integration-0.6.2.1-2026-09-08.md), and final context code validation is shown in [Contextual record](testing/context-six-audit-2026-09-08.md), and 40 steps entry is see [Implementation note](testing/clawbot-context-40.md). These records correspond to each APK, and do not imperse the acceptance of the 0.6.2.2 package.

- This version: 1011 items Android JVM test passed, no failure or skipping; 1186 items Flutter passed the test; 80 Node and 7 Python tests. debug APK was successfully built. The execution command is shown below and does not include the acceptance of the equipment operation of this APK.
- To be verified by the real machine; the same mission-complete capability with 0.6.0.3 has not been completed.
- The user's new feedback of 2026-09-08 22:35:04 `UncaughtException` is still missing the complete stack, has not been restored, has not been repaired. `Parent job is Cancelling` does not determine the original cause of the crash.
- DSH default sandbox has not yet passed the acceptance; this edition does not claim to have the problem resolved.
- The timing task has CRUD/reboot evidence and cannot replace the full acceptance of the background agent triggered by the timing.

## Integrated Baseline

2026-09-09 actually re-achires and merges `origin/main`(45d606b07) to generate a merge commit `cccea05e2`, no text conflict; based on the combined fact, the ancestor judgment of 09-08 below is not used as the basis for this verification. Introduce the main line Flutter/AGP Rely on changes such as upgrading and updating the service community QR code, and retain 0.6.2.2(14) and this branch repair.

After the merge, 80 Node, 7 Python, and 19 updated Worker tests passed. `flutter pub get --enforce-lockfile` Actual failure: this machine Dart 3.9.2The combined requirement ^3.13.0;The main line specifies Flutter 3.47.2. Currently Android SDK does not yet have the main line required for the API 37 platform. Combined Flutter/Android The build and device regression have not been recompleted and cannot be used before the merger APK/hash With test results as a new candidate for acceptance; compatibility toolchains must be prepared first.

The `origin/main` obtained by 2026-09-08 is `45d606b07`, which is the ancestor of `codex/integrate-local-fixes`, and the combined check returns `Already up to date`. All consolidated commits are retained, including `01fd832f6` and `8496e2adb`. There is no mandatory coverage of old labels that are different locally and remotely pointed to different.

## This execution entrance

The latest candidate package after subsequent list repair SHA-256 is `20d43f96dbedf90156afde229a3a295f757acff23ea6e10380580bbe581fccbe`, and the full amount of Flutter 1187 items is approved; the emumulator list opens, reopens, and restarts the entry check through. The result is updated below the status of the earlier candidate package and does not represent the new full 40-step device acceptance, as detailed in [List repair record](testing/drawer-lazy-2026-09-08.md).

```sh
./gradlew --no-daemon --no-parallel :app:testDevelopStandardDebugUnitTest :app:assembleDevelopStandardDebug -Ptarget=lib/main_standard.dart
cd ui
flutter test --no-pub
```

The script checks using `bash scripts/test-agent-runtime.sh --offline --skip-gradle --skip-flutter --skip-webchat`, this time running 77 Nodes and 7 Pythons, and then running 3 items of `node --test scripts/verify-clawbot-context-suite.test.mjs` separately; the three items are now added to the daily script, and you don't need to run it separately next time.

Native JDK uses Android Studio JBR, and Flutter uses existing local SDK. Gradle has a pre-existing warning. This APK metadata confirms `0.6.2.2` / `14`, SHA-256:`e8c094fad13c1c99c4672d745292e9a496256688905bf26983a422562afa41ad`. This is a debug candidate package, not a formal signature release product. At present, only the emulator `emulator-45562` is found, and this package is not installed. Evidence of existing 40-step devices corresponds to the last consolidation package, and the new candidate package device is returned to be executed.
