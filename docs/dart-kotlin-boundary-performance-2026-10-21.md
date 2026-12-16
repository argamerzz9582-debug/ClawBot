# Dart / Kotlin Boundary reconstruction and real machine results

This round centralizes the responsibilities of session/Token volume statistics, Office file resolution, and actual task scheduling to Kotlin owner, with Flutter retaining existing components, copy, animation, interaction, and display DTO. Cleaned 52 untascapable historical Dart files, producing a net decrease of Dart by 8,909 lines; effective testing migrates with duties and does not replace functional verification with a deletion test.

The clearest benefit of the real machine results comes from statistics: two service sequence calls dropped from 3,516 ms to 298 ms, and the encoding volume of the two statistical response loads decreased by 99.98%. Office's UI isolate is significantly less blocked, but the total loading time is trade-off: Excel is faster, Word and PowerPoint are slower. These results cannot be combined into a whole-software acceleration ratio.

## Results of measurement

The following are medians. Each group dropped two preheatings, keeping 12 samples, and 8 samples per class of Office.

| Operation | Total time to rebuild | Total time after refactoring | Total time-consuming changes | The median before/after maximum timer interval |
| --- | ---: | ---: | ---: | ---: |
| Session Activity + Token Two Statistical Services | 3,516.078 ms | 298.489 ms | Decreased 91.51%, about 11.8 times | 740.895 → 6.571 ms |
| Word: 3,000 paragraphs | 277.531 ms | 305.854 ms | Increase 10.21% | 274.595 → 34.312 ms |
| Excel: 5 Tables × 500 rows × 12 columns | 713.281 ms | 589.218 ms | Decrease of 17.39% | 710.331 → 45.750 ms |
| PowerPoint: 40 pages × 30 paragraphs | 129.287 ms | 176.024 ms | Increase 36.15% | 126.661 → 25.402 ms |

`maxTimerGapMs` is the maximum callback interval of Dart UI isolated 1 ms cycle Timer during a service call. The last column of the table above takes the median of these maximum intervals, reflecting the degree to which the event loop is blocked, **Not frame time, loss rate, or FPS**. Word, Excel, PowerPoint, this indicator is reduced by 87.50%, 93.56%, 79.94%.

Office Total Time-consuming includes full file parsing, native encoding/bridges, and Dart display DTO mappings. Moving to the background does not automatically reduce end-to-end time. This round does not claim Word/PowerPoint as a total load acceleration, nor does it change speed by reducing paragraphs, rows, columns, worksheets, or slides. The canonical JSON encoding and hash at the time of reporting generation do not count towards the service timing.

| Other indicators | Before the reconstruction | Refactoring | Explained |
| --- | ---: | ---: | --- |
| StandardMessageCodec encoding volume for two statistical responses | 28,227,790 B | 6,324 B | Reduce 99.9776%, the new response contains the localSummary required for account switching |
| Activity `am start -W` TotalTime, 7 times | 929 ms | 934 ms | Basically flat, no reliable start to speed up the conclusion |
| 6 seconds after start total PSS, 7 times | 369.049 MiB | 248.501 MiB | This observation point is reduced by 32.66%; not peak or long-term memory |

The statistical timekeeping is the order of the two services "first session, then Token", and the actual Dashboard is loaded in parallel, **298 ms is not a time-consuming page opening**. PSS/Start measurement using the actual statistical page; force-stop clears only the process, not the disk or SQLite file cache.

## Cross-resistion of the same machine

Saves the real refactoring before APK, and the installation is covered with a separate package during the optimization period; no workspace reset to the old commit. The official results only refer to the final frozen version, and the performance diagnosis implemented in the middle DOM/SAX is not mixed into the final sample.

Before the final installation, install the old APK saved again, each reserved 6 times, the median income: statistics 3, 523.564 ms, Word 279.049 ms, Excel 721.036 ms, PowerPoint 124.278 ms, the complete result SHA is still the same. The older version added 3 cold starts, the median TotalTime 936 ms, and PSS 389.660 MiB. The battery temperature is 31.6°C, and the final version is 31.8°C seven times; the first seven times the old version is 32.9–33.0°C, and the overall Thermal Status for all records is 0. This supports the difference between statistical/point-point PSS not only in the first old version of the operation, but still cannot exclude all system scheduling noise.

The device is a PJD110 / SM8650 / Android 16 connected by USB ADB, with a display coverage resolution of 1080×2376, 480 dpi, and a peak refresh rate of 120 Hz; this does not hold the assumption that each frame is running at 120 Hz.

## Building and Data Boundaries

- Baseline submission: `c6aa104947fc2cd75d4fedcc31e162c8256ce8de`.
- Flutter 3.47.2,ARM64 Profile AOT;APK has `libapp.so`, not JIT debug Flutter.
- Android Native parts inherit debug configuration, no R8 compression, build JDK 17; the full JVM/Robolectric test uses JDK 21 to be compatible with the existing ReTerminal JVM 21 class in the repository.
- Both diagnoses APK contain the same old Dart reference implementation, so APK volume, startup, and PSS cannot be directly used as the result of an official release package.
- Fixed independent application ID:`com.clawbot.ai.boundaryperf`. The official installation package `com.clawbot.ai` is not overwritten, emptied, or exported by this round.
- One fixed data set: 10,000 synthetic sessions, 100,000 synthetic tokens, 112-day range, and 5 original model names merged into 4 models ID; 3 generated OOXML containers contain only synthetic text for existing resolution capability stress tests.
- The benchmark is all completed in an unlogined state; the test account login smoke is performed separately and does not mix into the above sample. Do not add an account, password, VM authentication address, complete database, or device identity to the repository.

Final APK SHA-256:`321c4a84e639008e066b06e7919ec2f0d804ae1801a12e606e48f73886a79536` It is already on the equipment. APK The verification is consistent. Old APK SHA-256:`15f7cf37a303efdc537ce85b1ecd74872c81cf8910270cf42447fdbd67401622`.

## UIData and evidence of regression

| Inspections | Results | The extent to which it can be proved |
| --- | --- | --- |
| Screenshots of real machines before and after the statistical page | The content area and the Dashboard area are all 0 pixels. | Rendering of the page with the device, the same data, and the current topic |
| Statistically complete output canonical SHA-256 | Consistently before and after | Daily activity, consecutive days, weekly model Token, cache total, and sorting |
| Word/Excel/PowerPoint Full output SHA-256 | The three categories are consistent. | All output paragraphs, tables, headings and copy of the three synthetic packagings are consistent; untruncated. Empty content semantics are also covered by a single test. |
| Synthetic database `integrity_check` | `ok`;The number of rows and the hash of line-by-line content are consistent before and after | The benchmark operation did not modify these 110,000 synthetic records |
| Flutter Total test | 1,424 approved | Current test coverage of UI/interaction, channel, ACP projection and existing regression |
| app variant Kotlin/JVM/Robolectric Total single measurement | 185 classes, 1,290 approved; 0 Failures/errors/skips | `testDevelopStandardDebugUnitTest`, including Room query, visibility, Office 18 items and parsing queues/cancellation of 2 items |
| Dart Blank compatibility difference | 1,948 inputs, 3,896 normalize/trim comparisons, 0 differences | Final Kotlin Category comparisons Flutter 3.47.2 Belted Dart The Blank Semantic |
| Flutter analyze | 0 error;There are 523 items warning/info | Not the full warehouse stock lint cleaned into the current round |
| Official entrance complete Android build | `assembleDevelopStandardDebug -Ptarget=lib/main_standard.dart` is successful | Not just the probe entrance can be compiled |
| Entrance to audit / differential format | 360/360;`git diff --check` by | No remaining disconnected documents; proof of the full function of unequal dynamic paths |

The statistical card is consistent from the fade-in logic to the full rendering part, except to display the DTO type name replacement; office's existing components have not been changed. The underlying parser of damaged ZIP/XML may have different detailed error text, and the existing Chinese and English error categories and successful path content are protected by testing. The test pass and the single-page screenshot are not equal to the exhaustive real machine acceptance of all models, themes, network services and permission scenarios.

After the end of the benchmark, the user's test account is used to log in through the existing login form; platform routing reports are available. The new test package was initially rejected by the existing ACP initialization because it did not select the scheduling model, and then selected the official `qwen3.8-flash` on the existing scene model page, manually sent a new minimum test turn, received `OK` and completed status. After reopening from the session list, the user message and assistant replies are still there. Finally exit through the existing account service, the status review is `signedIn=false`. This validates login, model selection, ACP text round, historical re-opening, and exit login; the minimum turn was not expanded to be the networked real-network acceptance of all tools/authorized/back-end tasks.

After the test is completed, the created separate package has been uninstalled, the VM forwarding and private connection files have been removed, and the official package is still installed. The crash buffer of the current test process did not find a fatal record. The export of the original official database was rejected by automatic approval because it contained a private history and was not explicitly authorized; this round was completed using a new isolation library and synthetic data, without exporting the official library.

## Architecture and cleanup delivery

The statistical query is done by the `baselib` lightweight projection/SQL grouping, the `app` data service multiplexing hidden session and the Na account attribution policy, which no longer returns the full library content across the bridge. After the native read and Flutter queuing callback, there is an account switching isolation. No changes to the database schema, ACP identity, or life cycle.

Office opens the ZIP entry on demand, extracts the current paragraph/line/share string structure with SAX, and executes in the background and retains the concurrent boundaries of single-channel resolution at once; request inert reuse XMLReader. The single-entry XML is still fully decoded, showing that the DTO still returns Dart across the bridge, without claiming constant memory or zero cross-bridge cost.

Timed tasks remove the untastible Dart Timer, repeat rules, and second execution paths after permanently enabling native scheduling; continue to call sync/upsert/delete that is already scheduled for Kotlin. ACP Keep existing `Conversation -> Session -> Turn -> Item` without adding a reducer, a private event protocol, or a retry owner.

Remove 52 unattainable production Dart files and 7 exclusive death tests, and only delete the invalid parts of the mixed test; removes 11 direct dependencies without production references and the reservation package is not upgraded. Production Dart total net decrease of 266,785 B / 8,909 rows, Kotlin production increased by 31,609 B / 698 lines. The current local `.kt` total byte is higher than `.dart`; even if Reterminal is excluded, the production of Kotlin bytes is slightly higher than Dart. GitHub uses Linguist to handle the default branch of code bytes and cannot directly equal local numbers to current language tags. This round did not change the classification by changing `.gitattributes`.

Flutter still has services such as the HTTP/ETag/TTL cache for the model directory (parsing already in `compute`), interface preferences, and display projection. This round of delivery is the decomposition of the above heavy data path and the existing native owner, and it is not claimed that the whole project Dart is only available.

The complete list of documents, dependencies and language caliber is available in [Clearing the records](flutter-boundary-cleanup-2026-10-21.md); responsibilities and maintenance constraints are found in [Structure Description](dart-kotlin-boundary-architecture.md).

## Reproduction and original evidence

[Resubbishable scripts and steps](../scripts/performance/dart-kotlin-boundary/README.md) includes fixed stand-alone packet protection, synthetic data generation, original implementation export, VM driver, real StandardMessageCodec bytes, cold start/PSS sampling, and connection cleanup. The official entry and Gradle profiles were not modified for the probe.

[Machine-readable results](performance/dart-kotlin-boundary-2026-10-21.json) preserves the final time-consuming, complete output hash, cross-old samples, cold start temperature/PSS, APK identity, and test count. The machine is ignored by Git `build/performance/2026-10-21-boundary/` to retain the original log, two APK, screenshots, synthetic data and final source cade manifest; private VM connection materials should not be published.

Performance mode selection reference [Flutter Official performance statement](https://docs.flutter.dev/perf/ui-performance); the language classification refers to [GitHub Warehouse Language Description](https://docs.github.com/en/repositories/managing-your-repositorys-settings-and-features/customizing-your-repository/about-repository-languages).
