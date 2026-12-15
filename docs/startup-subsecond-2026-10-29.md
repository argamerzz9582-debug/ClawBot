# Third round of start optimization: about 1 second cold start and start page exit (2026-10-29)

This is the third round of historical records; the user then changes to package volume priority, and the current release delivery and the latest comparison are see [Installation package streamlines reporting](apk-size-performance-2026-10-29.md).

In the same PJD110 (Android_API 36), the same Flutter AOT/Profile configuration, the median process cold start of the final delivery candidate `delivered-profile.apk` was reduced from **1266.5 ms reduced to 1017.5 ms** to **249 ms / 19.7%**. The final 10 samples ranged from **995–1077 ms** and only **2/10 Strictly less than 1000 ms**. This supports "start for about 1 second", does not support "stable less than 1 second" or all devices can be open for seconds.

This round also canceled the system launch page exit animation after the first frame was ready. In the independent trace, the baseline and the intermediate candidate that only modified DEX/Launcher have 43 radial backfield animation records, with a final span of about 347 ms; the final candidates do not have these records. The animation disappears with `am start -W TotalTime` is different evidence that about 350 ms cannot be deducted from the final start time.

## Final comparison and measurement boundaries

| Same pattern of AOT/Profile | Number of effective | Median | Minimum – Maximum | Strictly less than 1000 ms |
|---|---:|---:|---:|---:|
| Baseline: `before-profile` two batches of merger | 10 | 1266.5 ms | 1229–1355 ms | 0/10 |
| Finally: `delivered-profile` | 10 | 1017.5 ms | 995–1077 ms | 2/10 |

- The baseline source code is `9a1d76878`; in the end, there were only three production changes: the DEX package, the Launcher end machine, and the MainActivity's system launch page back-up callback.
- Both sides use the same package name, debug signature, and `com.clawbot.ai/.activity.LauncherActivity` entry to keep the account, theme, history, and other application data. No uninstallation or emptiness of data.
- Each time first `force-stop`, wait for 1 second, and then `am start -W`; only `Status: ok`, `LaunchState: COLD` are accepted. After starting, wait for 3 seconds to check the process and extract the whitelist timekeeping log. Each batch of first start as a preheated single column, followed by all valid sample retention.
- The indicator is Android `TotalTime`, i.e. the first display of the process cold start to the activity. It is not equal to the launch page where all the visible animations end, network/model requests are completed, or all background services are ready. The system disk page cache is retained, not a full-cooled test for storage after the whole machine is restarted.
- At the beginning and end of each round of measurement, Thermal Status is `0` with a battery temperature of **32.3–33.2 °C**. The final batch is **33.1 → 33.2 °C**, and the two batches of baselines are **32.5 → 32.5 °C** and **32.3 → 32.3 °C**. The script only captures the status of the batch before and after, and does not monitor temperature control or lock CPU frequency frame by frame.
- Profile uses Flutter AOT, APK contains `libapp.so`, does not contain `kernel_blob.bin`; native still inherits Debug, `debuggable=true`, without R8 or resource shrinkage. Without the installation and measurement of the complete Release, this result cannot be called a release measurement, and the difference between Debug → AOT is counted as the current round of revenue.
- Formal time samples were taken separately from the atrace diagnosis, and the single time of trace was not mixed into the above median. This result only covers this device and the status of this data.

## Sample of all time

The following units are ms, and seven batches are retained in the actual order of measurement. The file name `final-profile` is the intermediate candidate, **The actual delivery candidate is `delivered-profile`**.

| Original JSON | Version content | The Official Sample | Median | After installation, this batch is first opened, and the single column is not included |
|---|---|---|---:|---:|
| `before-profile.json` | Baseline | `[1252, 1258, 1293, 1275, 1319]` | 1275 | 1317 |
| `after-profile.json` | Only DEX is not compressed | `[1017, 1055, 1018, 1028, 1052]` | 1028 | 1065 |
| `before-profile-recheck.json` | Returning the same baseline APK | `[1292, 1229, 1254, 1355, 1250]` | 1254 | 1290 |
| `final-profile.json` | DEX uncompressed + Launcher ends immediately | `[1039, 991, 977, 991, 989, 987, 1007, 974, 958, 1037]` | 990 | 1068 |
| `loader-profile.json` | Candidate + Flutter loader Preloader | `[1071, 1047, 1026, 1006, 1063, 1022, 1014, 1012, 996, 1013]` | 1018 | 1040 |
| `final-profile-recheck.json` | Retract the loader test and return the same intermediate candidate | `[998, 1027, 1019, 1017, 1019]` | 1019 | 1001 |
| `delivered-profile.json` | Final three changes to add instant removal of the system launch page | `[1002, 1023, 1019, 995, 1016, 997, 1077, 1020, 1037, 1007]` | **1017.5** | **1056** |

The two batches of baselines were combined for 10 times, the median 1266.5 ms was recalculated, and the old baselines reported in the previous round were not used. The intermediate candidate of 990 ms is not the final delivery time; it was retraced at 1019 ms, and the median of two batches of 15 mergers was 998 ms. Flutter loader Preload did not show stable returns and was eventually withdrawn. There is a time drift between candidates, and it is not possible to claim from a single batch of best results that each change has a separate definite gain.

[Original seven batches of measurement, product information and trace Summary](performance/startup-subsecond-2026-10-29.json) preserves all samples without removing the slower test.

## Change and Bottleneck Evidence

### 1. cancel DEX ZIP compression

`app/build.gradle.kts` will `packaging.dex.useLegacyPackaging` From `true` Replaced `false`;`jniLibs.useLegacyPackaging=true` remains unchanged. Currently `minSdk=29`, the setting restores the uncompressed DEX method used by AGP in API 28 and above, so that ART can directly map the aligned DEX, eliminating the runtime decompression overhead measured in this cold start.

Pairwise diagnostics compare only baseline and DEX individual changes, all of which are independent Profile trace:

| Main thread stage | Baseline | Only DEX is not compressed |
|---|---:|---:|
| `Extract dex file` | 40 times, total 297.862 ms | 0 times |
| `Verify dex file` | 40 times, total 202.902 ms | 40 times, total 197.282 ms |
| `OpenDexFilesFromOat` | 502.699 ms | 199.215 ms |

This is positioned at the true cost before `Application.onCreate`. The decompression disappears, but the DEX validation still exists; there is no removal of the validation step, and no elimination cost is counted as the entire original DEX loading phase. The final candidate independent trace also does not have `Extract dex file`, whose verification total is 194.072 ms, and `OpenDexFilesFromOat` is 196.013 ms.

The baseline is the same as the DEX single candidate after the finished product ZIP decompression, and the compressed method of 40 DEX from DEFLATED(8) to STORED(0), the data offset of the non-compression DEX all meet the 4-byte alignment; JNI packaging has not changed. This proves the packaging difference more directly than comparing only source code snapshots. No new `android:useEmbeddedDex=true` has been added in this round: It will change the strategy of ART using AOT/JIT, not a necessary condition for eliminating ZIP compression.

- [AGP DEX packaging Definition and API 28+ default behavior](https://developer.android.com/reference/tools/gradle-api/9.3/com/android/build/api/dsl/DexPackaging)
- [ART Direct Mapping of Uncompressed and Aligned DEX](https://android.googlesource.com/platform/art/+/refs/heads/main/libdexfile/dex/dex_file_loader.cc)
- [useEmbeddedDex and ART compilation policy](https://developer.android.com/privacy-and-security/security-dex)

### 2. Launcher ends immediately after forwarding

`LauncherActivity` is still the original component, continue to receive and forward the startup intent, and retain the old QuickLog entry branch. Ordinary start in `startActivity` Immediately after `finish()` Remove the original until `onStop` End the path to avoid contentless Launcher and continue the display/recovery process.

There is no change to activity-alias, no change of Main's launch mode, and no rewrite of the old PendingIntent target. The intermediate candidate and the results of the retest are retained, and the final conclusion uses the final actual delivery of APK.

### 3. Remove the system boot page immediately after the first frame is ready

`MainActivity` Only native `splashScreen.setOnExitAnimationListener` is registered at API 31 and above, and `remove()` is called immediately when the system handover start page is out of the field. Flutter The original first frame drawing gate control is still there; this change is for additional out-of-field animations after the first frame of the home page is ready.

Search for `SplashScreenExitAnimationUtils$RadialVanishAnimation` in the full system trace:

| A single independent trace | Number of radial animations drawn | The first to the last paragraph. |
|---|---:|---:|
| `before-profile.trace` | 43 | 347.149 ms |
| `final-profile.trace`, has not cancelled the animation | 43 | 346.996 ms |
| `delivered-profile.trace` | 0 | Not applicable |

These are system animation-drawing events, not the first frames of 43 additional applications. They prove that the machine's mid-radious exit animation has disappeared, which does not represent the independent statistics of the time visible to the complete user. The final screenshot confirms the normal home page and the original history; the recording screen was not successful, so it does not declare that the blank acceptance of the entire start-up process has been completed, and the inspection cannot be replaced by `TotalTime` or the absence of the event.

## APK Volume and product identity

| Product | Number of actual bytes | The actual size. |
|---|---:|---:|
| `before-profile.apk` | 86,669,253 | 82.654 MiB |
| `after-profile.apk`, only DEX does not compress | 134,767,229 | 128.524 MiB |
| `delivered-profile.apk`, the final three changes | 134,964,115 | **128.712 MiB** |

Finally, APK increased by **46.058 MiB** over the baseline. 128.524 MiB is an intermediate candidate and cannot be used as the final volume. For naked APK downloads and ADB transmissions without additional transmission compression, this increases the actual amount of transmission; the total disk occupancy after the device is installed is not measured in pairs. This Gradle DSL does not control DEX compression when APK is generated from AAB.

- Baseline SHA-256: `8dd96eb8a1a2dfbca2060cf96f1076572d5e6f16836dc3b0d57ada24a641b938`
- Final SHA-256:`f344fb4a599816c76f7538c7cfe3de2c84c78f805a34b124b62113ab1d51fa8a`

The measurement script checks the installed monomer `base.apk` SHA-256 at the start of each batch to be consistent with the specified local product. The hash that the final device checks again is consistent with the final SHA-256, and `apksigner verify` and `zipalign -c 4` are all passed; five candidates for APK of 40 DEX hashes, compression methods and alignment information with the original JSON archive. The device eventually retains the measured `delivered-profile.apk`.

## Resurrection

This round of package changes takes place in the Gradle configuration. The old `prepare.py`/`snapshot.init.gradle` only isolates Flutter from some native source files, and cannot freeze the package difference separately. At present, it is necessary to prepare the baseline `9a1d76878` and the source code containing only the final three changes, saving the actual build configuration, the build command, and APK; do not switch versions directly and repeatedly in a workspace that contains unsaved modifications.

Create a measuring profile with a temporary init script without modifying the repository to publish a signature or read the release key. The original JSON saves the full temporary init for actual use, which also temporarily overwrites the Release signature, but this report does not have a release or measurement installed. The following resupposing snippets only retain the settings required by Profile, without changing the Release signature:

```groovy
// Save to /tmp/clawbot-startup-profile.init.gradle
gradle.beforeProject { p ->
    p.plugins.withId('com.android.application') {
        if (p.path == ':app') {
            p.extensions.getByName('androidComponents').finalizeDsl { android ->
                def profile = android.buildTypes.maybeCreate('profile')
                profile.initWith(android.buildTypes.getByName('debug'))
                profile.matchingFallbacks = ['debug']
                profile.debuggable = true
                profile.minifyEnabled = false
                profile.shrinkResources = false
            }
        }
    }
}
```

Build in each fixed source directory and immediately copy the product to a different evidence directory to prevent next build coverage:

```sh
./gradlew --no-configuration-cache \
  -I /tmp/clawbot-startup-profile.init.gradle \
  :app:assembleDevelopStandardProfile \
  -Ptarget=lib/main_standard.dart
```

The product path is `app/build/outputs/apk/developStandard/profile/app-develop-standard-profile.apk`. Check each finished product for Flutter compilation mode, DEX compression/alignment, signature and hash, and then install measurements:

```sh
adb -s <serial> install -r <artifact>/profile.apk
python3 scripts/performance/startup/measure.py \
  --serial <serial> --apk <artifact>/profile.apk \
  --output <artifact>/profile.json --label <variant> \
  --mode profile --runs 10 --warmups 1
```

Use the same screen, power, network and application data conditions before and after. Check the time drift in the order of baseline, candidate, and back-up baseline, and finally return to the final candidate that has been measured. The independent trace uses the `am wm view dalvik res binder_driver sched freq` category and application package name to save the application PID and only counts the target process main thread DEX stage; system-out animations are checked in the system-wide trace. Do not save irrelevant logcat or credentials.

## Validation of status and boundaries

- Seven batches of samples, medians, preheating and temperature of measurements of JSON have been cross-checked. The final 10 times were successfully cold-started and a single survival application process was checked 3 seconds after startup.
- DEX The difference and pairing trace of the individual finished product has been checked; the final candidate of the independent trace has confirmed that there is no DEX decompression and no radial exit animation record.
- The compression/alignment, signature and device retention hash of the final product DEX has been verified; the "all entry identical" set of DEX single entries cannot be used for the final APK with a modification of Kotlin.
- The final screenshot `delivered-home.png` has confirmed the normal home page and the original history, and MainActivity gets the focus. The screenshot remains local only and does not place historical content in the repository.
- The file writing of the system record screen is rejected, the stdout mode is stagnant and no video is available; the recording acceptance of the entire start-up process is not completed, and no black screen/white flash can be declared frame by frame. API 31/32 is not covered by the actual machine.
- The shell `screenrecord` process left over from the record verification is in a waiting state; the device rejected the SIGINT and SIGKILL cleanups for the process. Without modifying the device permissions or ending the system recording application, the mobile phone cleanup can be restarted at a convenient time. This round of official start-up measurements was completed before the recording attempt.
- This is the start-up link verification, which does not mean the end-to-end acceptance of remote models, voice, terminals, background tasks and all equipment.

The original seven batches of values, APK information, finished product checks, production diff and actual temporary init have been archived to the matching JSON. The original trace and screenshots are reserved only in the local evidence directory, and the repository only saves the necessary statistical summaries.

This report follows [Second round of start-up optimization report](startup-performance-2026-10-29.md). The median of the 1.287 second profile in the old report, the final installation status of the Debug, and the verification record at the time were in the previous round of history; this round uses the newly collected AOT/Profile baseline with the final delivery candidate, without mixing the sample.
