# APK Comparison of weight loss and start-up speed (2026-10-29)

> A follow-up finished product audit found that the version had Gson reflection-by-cut, the precise retention rules were filled and the revised version (36.738 MiB) was installed, and 25 items of the same set of finished product regression tests were passed. This page retains the original volume and start-up measurements and cannot be used as a functional acceptance conclusion; see [Release Cracture Compatibility Audit](release-shrinking-audit-2026-10-29.md) for the current state.

According to the delivery choice of "package volume priority" in this round, change **Flutter Release AOT + native Release/R8 + resource shrinkage + DEX compression**Retain the previous Launcher immediately ends and removes the system boot page when the first frame is ready. Finally APK from **128.712 MiB down to 36.728 MiB**, reduce **91.984 MiB / 71.5%**; the median starting of the same machine's current wheel is reduced from **1024 ms down to 474 ms** to **53.7%**.

This is a change in delivery from the measuring Profile to the full release, and cannot attribute the entire volume or start-up gain to DEX compression. The individual comparison within the release shows that the compression of DEX saves **8.201 MiB / 18.3%**, and the median difference between the two batches of start-up is **3 ms**, which is not enough to prove the stable speed difference, so a smaller compression package is eventually used.

## Same-machine measurement

| Building a program | APK Actual number of bytes | APK Size | Number of effective | Median cold start | Scope |
|---|---:|---:|---:|---:|---:|
| Original Delivery Profile, DEX Uncompressed | 134,964,115 | 128.712 MiB | 5 | 1024 ms | 1000–1047 ms |
| Release, DEX is not compressed, comparison | 47,111,929 | 44.929 MiB | 5 | 471 ms | 454–499 ms |
| **Release, DEX compression, final selection** | **38,512,421** | **36.728 MiB** | **10** | **474 ms** | **453–502 ms** |

The official sample and the first start of each batch are retained in ms:

- Profile:`[1047, 1000, 1024, 1028, 1013]`;The first column opens with `1057`.
- Release is not compressed: `[454, 499, 471, 468, 483]`; the first column opens with `522`.
- Release compression: `[453, 502, 481, 485, 493, 476, 472, 466, 468, 470]`; the first column opens with `472`.

The equipment is PJD110.Android API 36 at the entrance. `com.clawbot.ai/.activity.LauncherActivity`.Wait 1 second after each `force-stop`, use `am start -W TotalTime`, and only accept the successful `COLD` start; each batch is first opened as a preheating single column. The 3-second check process is still alive after startup. No account, history, and other application data have been uninstalled or emptied, and the system disk page cache is retained.

This indicator is the process cold start to the activity for the first time, not the first installation time, the whole machine restart after the cache full cold, the network/model ready, or all the background service completion time. The three batches of start and end of Thermal Status are `0`; the battery temperature is **31.9→31.9 °C,31.6→31.6 °C,31.6→31.7 °C**, and the temperature control or fixed CPU frequency is not monitored frame by frame. Samples are different and are not randomized, and the 3 ms difference cannot be interpreted as determining the cost of compression performance.

The previous report 1017.5 ms was the result of the previous round of 10 results of the same Profile APK; this round was re-harvested 5 times to get 1024 ms, without mixing the old samples into a new comparison. The entire sample, temperature, product and verification information are available at [Original JSON](performance/apk-size-2026-10-29.json).

## Where is the size reduced?

The following is the actual occupation of ZIP entries in APK, MiB; excludes ZIP directory, signature, and layout gap:

| Category | The original profile | Release Uncompressed DEX | Release compression DEX |
|---|---:|---:|---:|
| DEX | 91.363 | 14.516 | 6.315 |
| Native libraries and Flutter AOT(`lib/`) | 18.518 | 13.903 | 13.903 |
| assets | 14.179 | 13.710 | 13.710 |
| Android resources | 2.837 | 1.267 | 1.267 |
| Other entries | 1.336 | 1.337 | 1.337 |

The main change is that the existing Release R8/resource contraction is truly involved in delivery: DEX from **40, original 95,801,088 B** down to **2, original 15,221,120 B**. The Flutter release also shrinks the AOT/ engine library and removes the Profile's VM service library. Resource shrinkage and Release package compression further reduce the footprint. Because the DEBUG constant and the Flutter build pattern are also different, these cannot be combined into a strictly isolated R8 experiment.

The two release APK all ZIP entries after decompressing the byte is exactly the same; the single comparison only changes the DEX compression and ZIP layout. JNI's packaging settings remain as it is, with no manual deletion, model, terminal runtime, or image/font resources, and no shrinkage by removing existing persistent field protection rules.

The uncut of the last round of about 91 MiB DEX before the start of the decompression cost is high, so the choice is not compressed; after this round R8, only about 14.5 MiB is the original DEX, and after re-measurement, a smaller compression method is used. This selection is based on the results of this round of Release finished product, and does not apply the decompression cost of the previous round of Profile to Release.

## Build Switches and Resimations

The only new production configuration in this round is `app/build.gradle.kts`:`CLAWBOT_COMPRESS_DEX` default `true`; can be explicitly transmitted `false` to build an uncompressed contrast. Release The existing R8 and resource contraction remain enabled, and the previous two activities started the optimization reservation.

Daily lightweight delivery uses Release. When using an existing publish signature configuration, build the default compressed version in the repository root directory:

```sh
./gradlew --no-configuration-cache \
  :app:assembleDevelopStandardRelease \
  -Ptarget=lib/main_standard.dart
```

The control command of DEX is not compressed:

```sh
./gradlew --no-configuration-cache \
  :app:assembleDevelopStandardRelease \
  -Ptarget=lib/main_standard.dart \
  -PCLAWBOT_COMPRESS_DEX=false
```

Both times output `app/build/outputs/apk/developStandard/release/app-develop-standard-release.apk`, and copy as soon as you build it into different files to avoid overwriting. The measurement uses the existing `scripts/performance/startup/measure.py`, Release transmits `--mode release`, and checks the installation of the APK hash before each batch is consistent with the local product.

The native verification uses a temporary init script, and only in the build process allows Release to use existing Debug certificates to overwrite the installation and retain the original data. The certificates on both sides are consistent. The repository's release signature configuration has not changed, and the release key has not been read or modified. The original JSON saves the actual build settings; official distributions still use the original release signature.

`scripts/install-dev.sh` Build and install Debug by default for development and debugging, not for daily lightweight Release delivery here; this round did not change the script.

## Validation of boundaries

- The final selection is `release-compressed.apk`, SHA-256:`e48f8130e054cae47a1f4317c55f73d3bdceb59d34520d9c4a31592e1adf21fe`. The device has installed a hash of APK exactly the same, signature validation and ZIP check through, and ultimately the compression release is retained.
- **37 Focus Compatibility Tests**: Persistent JSON 6 items, Provider store 10 items, ChatGPT registered codec 7 items, voice configuration 6, Provider bootstrap 8 items. The current build does not provide the requested Release single-test task, and the initial attempt did not enter the test assertion; it then runs on the supported Debug variant. You cannot call these 37 items a test of R8.
- R8 The finished product is checked separately:`AcpAgentProfile`,`StoredModelProviderProfile`,`ModelProviderProfile`,`SceneModelBindingEntry`,`SceneVoiceConfig` The set of five instance field names for a critical persistence class is consistent with the original Profile. The actual release of 10 cold starts successfully, checking for a single survival process; deadly exceptions, plugins missing, class/method loading failures, and plug-in registration failures are all 0 whitelist error counts.
- The final screenshot confirms the normal home page and the original history, and does not claim to complete all UI interactive acceptance. The above JVM test, finished field inspection and real machine start-up evidence are recorded separately and cannot be replaced by each other.
- The original MMKV of the device checks the CRC in a read-only way and parses the valid record to confirm that the target old TTS configuration does not exist, and this does not trigger the migration when reading; no original data was changed. The official service address after Release compilation is HTTPS, and the existing endpoint security policy remains unchanged.
- This round does not re-test the screen, does not declare that the recording screen has been completed or frame by frame without white acceptance; the start-up data only represents the above-mentioned equipment and data status, which is not equal to the full link acceptance of the function of the model, voice, terminal, background task or all equipment.

This report follows [Start the report in about 1 second.](startup-subsecond-2026-10-29.md). This round is based on the user's latest package volume priority requirements, and finally retains the compression release, rather than retaining the previous round of Profile as the daily installation version.
