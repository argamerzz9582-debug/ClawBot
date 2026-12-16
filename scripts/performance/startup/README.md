# Android Cold start-up in pairs

`measure.py` Measurement `am start -W`'s `TotalTime`: The process is finished until the activity is first displayed. This is not a storage cold cache after the whole machine is restarted, nor is it the first installation/network/model request completion time. By default, it is preheated after 1 installation, then tested 5 times, and waits for 1 second after each `force-stop`. Do not uninstall, do not empty application data; this will stop the current process and its ongoing tasks.

## Freezing source code

Execute `prepare.py --output /tmp/<new-directory> --change <file> ...` in the repository root directory. `--baseline` default `HEAD`; only the production files for this optimization change are listed, and these files must be the same as the revision before optimization. The tool copies the current source code of Flutter lib, app/baselib's Java/Kotlin to before/after, and then replaces only the specified file in before with the baseline content; the same other workspace modifications are retained on both sides. `sources.json` Save file-by-file SHA-256 and verify that the two source codes are only different on the specified file. Additional round of optimization can be used `--common-snapshot <existing-variant>` fixed other source code, only from the workspace to update the `--change` file; Before reusing the old baseline APK, it must be confirmed that the before all the hashes of the old and new `sources.json` are the same.

The remaining modules, resources, Gradle configurations, and dependencies must remain unchanged during the two APK periods of build. The tool does not modify the current source code, does not checkout, and does not write the git state.

## Building

Replace `<variant>` with `before` and `after`, and `<snapshot>` with absolute snapshot directory:

```sh
./gradlew -I scripts/performance/startup/snapshot.init.gradle \
  :app:assembleDevelopStandardDebug :app:assembleDevelopStandardProfile \
  -Pkotlin.incremental=false \
  -PstartupSnapshot=<snapshot>/<variant> \
  -Ptarget=<snapshot>/<variant>/ui/lib/main_standard.dart
```

Copy two APK to your respective snapshot directory after each build, avoiding the next build overlay:

```sh
cp app/build/outputs/apk/developStandard/debug/app-develop-standard-debug.apk <snapshot>/<variant>/debug.apk
cp app/build/outputs/apk/developStandard/profile/app-develop-standard-profile.apk <snapshot>/<variant>/profile.apk
```

Only to disable Kotlin incremental compilation for this source path switching, to avoid the class cache residue of the old source root. Do not change the default value of the repository Gradle. The Profile uses the debug package name, signature, and native configuration, and Flutter uses AOT; Comparing the Profile with Profile alone, debug → Profile cannot be counted as a code optimization benefit.

## Installation and measurement

```sh
adb -s <serial> install -r <snapshot>/<variant>/debug.apk
python3 scripts/performance/startup/measure.py \
  --serial <serial> --apk <snapshot>/<variant>/debug.apk \
  --output <snapshot>/<variant>/debug.json --label <variant> --mode debug
```

The Profile uses the same command to change the file name to `--mode` to `profile`. The program checks that the base APK hash installed by the device is the same as that of `--apk` and only `LaunchState: COLD` is accepted. Output retention of all test times (preheating clear mark), median, range, temperature, thermal state and whitelist start time; Not a full logcat or credentials are reserved. Do not change the theme, account, history, network, device power/screen status.

It is recommended to do it before, then after, and then return before the verification time drift, and finally after. All valid samples should be reported, not just the fastest round. After installation, the first single column can not be mixed into the regular cold start median.
