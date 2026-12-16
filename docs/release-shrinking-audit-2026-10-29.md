# Release Cut Compatibility Audit (2026-10-29)

After the finished product audit of the compression release of the previous round of **36.728 MiB**, the actual Gson reflection contract regression: part of the deserialization target class and generic information were cropped, and the Kotlin default constructor was removed. Home can start, plugins can be registered, and field names still exist, are not enough to rule out these problems.

The SHA-256 of APK before repair is `e48f8130e054cae47a1f4317c55f73d3bdceb59d34520d9c4a31592e1adf21fe`, the actual size is 38,512,421 B(36.728 MiB). Twenty-five separate instrumentation fixtures have been executed on this installed release, and the result is **19 Passes and 6 Failures**, and all six sets of reflection problems are resupbed. The restored Release is built with 38,522,525 B (36.738 MiB), adding only **10,104 B / 9.867 KiB / 0.0262%**. The modified version is overwritten for installation, using exactly the same independent test APK, **25 of them all passed**.; the test tool has been removed. Two versions of each of the five process cold start, the median is **440 → 500 ms**, this round observed an increase of 60 ms, did not write the start speed completely unchanged.

## Positioned reflection problems

The first three have been checked to the error control stream in the actual Release DEX, and the last three have been checked for the source code and the finished constructor contract. The six sets of issues are further confirmed by the real machine fixture before the fix: they directly use the class of the installed target APK and Gson, but only parse the synthetic record and do not call the real business store.

| Scope | Actual product evidence | Functional effects |
|---|---|---|
| Accurate alarm clock recording | The `ExactAlarmRecordRaw` class does not exist; the original `TypeToken` generic becomes `List<Object>`; production read loop enters the `ClassCastException` path when it encounters non-empty elements | Non-empty alarm clock records do not recover normally |
| List of built-in skills | `BuiltinSkillManifest` / `BuiltinSkillAsset` class identity disappears; production code transfers non-empty resolution results into anomaly branches and captures them. The APK list actually contains 5 skills | The list is considered empty and the built-in skills cannot be initialized properly. |
| The official embedding response | `EmbeddingResponse` / `EmbeddingItem` class identity disappears; production `embed` to non-air resolution results into the `ClassCastException` path | Even if the network returns successfully, it cannot achieve vectors. |
| ACP Agent Health Records | `AcpAgentHealth` No-seng constructor was removed | When Gson uses the allocation path that does not execute the constructor, the missing `capabilities` becomes `null` instead of the default empty mapping |
| Skills Registration Record | `SkillRegistryEntry` No-seng constructor was removed | Missing field record `enabled`,`source`,`installState` lost `true`,`user`,`installed` Default value |
| Official VLM configuration | `OfficialVlmOperationConfig` No-seng constructor was removed | The missing `apiBase`, `model`, `wireApi` become `null`, and the subsequent normalization logic cannot be processed by a non-empty string. |

The production read boundaries are located at `AgentAlarmToolService`, `AgentSkillRuntime`, `PlatformEmbeddingGateway` and the corresponding configuration owner. Normal class mergers/inline are not defects in themselves; the argument here is that the reflection still relies on the target class identity, generic parameters, or constructor default behavior, and the final DEX is no longer sufficient for the contract.

## Scope of restoration

`app/proguard-rules.pro` to **20 precise DTO types** to retain class identity, constructor, and field: Strengthen 17 existing active model rules and add protection for 3 target types. The old rule that only retains the field name cannot prevent the target class from being merged/cruted or the no-segmator to be removed.

Ordinary methods that are not listed can still be cropped and optimized; there is no full-inclusive shutdown R8, and no old model of no production caller is restored. Release AOT, resource shrinkage and DEX compression continue to be retained. The non-caller `ModelSceneConfigCache.CacheData/Metadata`, the old terminal reflection inlet, etc. are not reintroduced due to this audit.

After the built fix APK compared with the old Release, ZIP entries have not been added or removed. Except for two DEX, corresponding dexopt files and version control metadata, the assets, Android resources, and the decompression bytes of the native library are all the same. This means that the repair was not restored by a large number of resources in exchange for compatibility; the following real machine finished product fixture further validates the corresponding runtime behavior.

## Check the finished product of plug-ins, JNI, resources and components

This part compares the original Profile with the above-mentioned pre-fix release, and the conclusion only covers the boundary in the table; it does not conflict with the Gson problem that has been discovered. The desensitization summary is available in [Finished product check JSON](performance/release-shrinking-artifact-audit-2026-10-29.json).

| Scope of inspection | Results |
|---|---|
| Flutter Registered entrance | `GeneratedPluginRegistrant.registerWith` is retained; all 14 plug-in classes and insenging constructs exist and are still independent FlutterPlugin implementations |
| Key assets | The 351 assets of the original Profile are the same in Release; includes scan code model, terminal rootfs/proot, ClawBotFlow ZIP, ACP script and built-in skills. Only two new dexopt files have been added. |
| Manifest Components | The same set of names for 50 components on both sides; there are 49 local component classes. The only thing that is not DEX on both sides of Google `ModuleDependencies` are `enabled=false` metadata declarations |
| JNI Method | Termux 4/4,FlutterJNI 42/42,MMKV 82/82,Barhopper 8/8 The method signature is consistent; 6 Java JNI Exports and Counterpart Methods of Dartjni |
| Native Library | Remove only Profile `libvmservice_snapshot.so`; `libapp`, `libflutter`, `libdartjni` change with the release mode, the remaining 9 SO bytes are exactly the same |
| Dynamic resources | Practical DEX Checked in 12 `getIdentifier` Calling; the application and terminal rounded query point to the system `android` resource. The rest are general media, images, Google services and Flutter localization portals, not targeted to specific missing application resources |

The following normal optimization false positives were not falsely reported as defects: Flutter localized callbacks merged into another category, and mapping can still correspond to the actual method; unused Camera SurfaceUtil, DataStore multi-process counters, and some Jansi native API were cropped. The old xededitor terminal reflection target does not exist in the original APK and the caller is not used. Retaining unexported JNI in SO does not mean that the corresponding Java class must remain.

These checks prove that the corresponding registration entrance and resources are still there, which does not mean that the actual scan code, audio and video playback, album selection or terminal runtime function acceptance has been completed.

## Repair of the actual DEX review

After the independent read correction version APK, **20/20 model, 143/143 instance field, 11/11 Necessary non-segment constructor** is all passed. The reminder record of `List<? extends ExactAlarmRecordRaw>`, the skill list of `List<BuiltinSkillAsset>`, and the vector response of `List<EmbeddingItem>` / `List<Double>` generics have been restored. The three production analysis methods all restore the specific type of read and successful return path, which no longer contains the previous inevitable `ClassCastException` instruction.

Build, model-by-model check, hash, volume, and device execution results are available at [Verify the record JSON](performance/release-shrinking-validation-2026-10-29.json). The release build was successful (2 minutes and 12 seconds), ZIP integrity, and existing Debug certificate signature verification. This segment is a static review of the finished product; the results of the equipment execution are also listed below.

## Validation method directly for installed release

The new [Independent verification tools](../scripts/verification/release_artifact/README.md) executes the fixture through the target ClassLoader, using the target DEX that is installed and passed through R8. Verify that APK does not repackage the target class, Gson, Room, or Flutter, and does not rely on recompiling `:app` instead of the finished product.

Isolation measures include an independent `:release_audit` process, a normal `android.app.Application`, no start-up target providers, and a pre-construction process, Application identity, and a target non-Debug tag, and an APK hash to be checked. JSON The inputs are all synthetic records; do not read the real history or credentials, do not call the production store getter, do not write to the original configuration.

The two versions of the actual execution override the reflection model/default field default, the APK built-in skill list, 14 plug-in constructs, the `exit 7` subprocess in the native PTY, and the Room generation schema and the in-memory database SQL. This range does not start Dart, does not connect to the Flutter engine, does not activate the camera, does not run the Agent, and does not install the terminal distribution.

An early attempt to return "cannot find the instrumentation information" and not enter any business fixtures; this result is neither a run-time resuming of the test pass or the model regression. The `targetApkSha256`, each case, and number of failures in the valid result must be read, and the acceptance cannot be replaced by the shell command.

After the test tool is approved for installation, the `targetApkSha256` that is effectively run before repair is exactly the same as the old release above, and the process is `com.clawbot.ai:release_audit`, and the isolation guard passes. The six actual failures are as follows:

| Fixture | Actual results before repair |
|---|---|
| `alarm_record_generic_roundtrip` | Assertion failure: the record is decoded to `com.google.gson.internal.LinkedTreeMap`, the Raw type is not required |
| `bundled_skill_manifest` | `ClassNotFoundException` |
| `memory_embedding_response` | `ClassNotFoundException` |
| `agent_health_missing_field_defaults` | Assertion failure: The missing `capabilities` default becomes `null` |
| `official_vlm_missing_field_defaults` | Assertion failure: The missing `apiBase` default becomes `null` |
| `skill_registry_missing_field_defaults` | Assertion failure: `enabled` The default value is lost |

19 passes items include isolation guards, QuickLog defaults, Provider new and old field compatibility, 14 plug-in constructs, native PTY subprocesses with return code of 7, and Room in-memory database schema/SQL check. The plug-in construction cannot replace the interactive acceptance of the plug-in after the connection engine or the full function by only proving this construction boundary. The old version of `INSTRUMENTATION_CODE: 0` is `RESULT_CANCELED`, which cannot be used as a complete pass. The restored version returns `RESULT_OK`(`-1`), 25 items are passed and no `runnerError`, and the target APK SHA is exactly the same as the revision. Two old versions of `ClassNotFoundException` There is also evidence that the actual production of bytecode must be thrown wrong, not only by the original name does not exist to determine the wrong crop.

## Before and after the repair results and the current acceptance status

| Project | before repair | After the repair |
|---|---|---|
| Built APK SHA-256 | `e48f8130e054cae47a1f4317c55f73d3bdceb59d34520d9c4a31592e1adf21fe` | `7f1c2ad5c213ca90e45774c809365f746557c2f7da0cb3cbf6ef0a7f6f3fd4a4` |
| APK The actual size. | 38,512,421 B / 36.728 MiB | 38,522,525 B / 36.738 MiB;Increase 9.867 KiB |
| Effective Release Irtan | **25 items: 19 Passed, 6 failed; target APK hash match** | **25 of them were adopted; the same test APK; target hash matching** |
| This round of process cold start (5 times each) | `[441, 440, 422, 422, 444]`;Median **440 ms** | `[509, 483, 500, 473, 502]`;Median **500 ms** |
| Final equipment products, signatures and integrity | As a baseline archive for this round | Overwritten installation and the device SHA is consistent; the signature is consistent with the old package, and the ZIP integrity is passed; the test tool has been removed. |

The previous round of the baseline APK of 10 times `TotalTime` median was 474 ms, see [The slimming report.](apk-size-performance-2026-10-29.md); it is a historical reference and does not automatically act as a comparison before and after the repair of this round. This round re-collected five samples in each of the two versions, with the first preheating of 491 ms and 499 ms, which were not included in the median. Wait 1 second after each force-stop, use `am start -W TotalTime` to confirm the main process survival after 3 seconds of start; the application data and system page cache were not emptied. The front and rear battery temperature are 27.5→27.6 °C, 27.8 → 27.9 °C, Thermal Status are 0. The two groups are executed sequentially, not randomly interleaved, and cannot be strictly attributed to a single change to all 60 ms differences; this round shows that the modified version of about 0.5 seconds shows the activity, not the network/model full readiness time.

The final device APK hash check is consistent, and the main process survives; the last launch fatal exception, plugin missing, class/method loading failure, and the plug-in failed whitelist count are all 0. Read-only screenshots confirm that the normal home page and existing history articles can be seen. Uninstall only the independent test package `com.clawbot.ai.releaseaudit` and retain the modified version master application; the master application data is not uninstalled or emptied.

## The Evidence Border

- The 37 compatibility single tests in the old report ran on the supported Debug variant and did not prove the reflection contract of the R8 finished product. This independent instrumentation is used to fill this gap.
- The original Profile/Release field has the same name and can only prove that the field exists; it cannot be proved that the reflection target class, generic Signature, no-segment constructor, and default values are complete. The verification standard has been tightened here according to the actual counterexample.
- The finished product inspection does not read the user credentials. The independent process of the fixture and the in-memory data isolation must be demonstrated at runtime and cannot be omitted from the guard because the test code appears to be read-only.
- Before fixing the real machine fixture has reproduced 6 issues, and all 25 of the fixes have been passed. This conclusion covers the finished product test listed in this report and does not equal full functional acceptance. Cameras, network models, real audio and video, existing alarm clock triggers, background tasks, and complete UI interactions still require their own end-to-end evidence.
