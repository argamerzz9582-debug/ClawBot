# Issue #538: Historical tool record reading causes Java to run out of the pile

Date of investigation: 2026-09-23. Corresponds to [issue #538](https://github.com/omnimind-ai/OmniBot/issues/538).

## Posting of Package Evidence

Analyze GitHub Release's `ClawBot-v0.6.3.1-standard.apk` and guess the class name without other built mapping.

- APK SHA-256:`d263a932aacaa59bc3958ccf6ec58287b3944acf66448d5b8218d6efef79bfb3` It is consistent with the release asset digest.
- DEX `.source`:`r8-map-id-bf610230afafc604565ed1463a3ad4eaee330e4783645e07c432c95a1064140c` Consistent with the report.
- Use `apkanalyzer dex code --class zn <apk>` (and `ny`, `op`, `xo`) to check the actual bytecode, SQL, string constants, and call relationships.

| Frames in the report | Publishing package bytecode corresponds to source code |
| --- | --- |
| `zn.X` | `fullText` in `AgentConversationEntryDao.hydrate`: Read the 32 KB database BLOB shard, and then `ByteArrayOutputStream.write(chunk)` |
| `zn.Y` | `hydrate`: Recover summary and payloadJson |
| `zn.T` | `getLogicalThreadPage`: item by item hydrate, but accumulate the complete string into a one-page List |
| `op.d` | `AgentConversationHistoryRepository.buildToolCardMessage`: parse the original text, build preview, the original text to UTF-8 to calculate SHA-256, write a file and generate artifact |
| `ny.b / ny.r / ny.i` | `AgentWorkspaceManager.buildArtifactForFile / shellPathForAndroid / isWithin` Path Conversion and Inspection |
| `xo.t` | History message list loading coroution, calling `op.d` construction tool card |

Both crashes belong to the history-disposing reading chain. The second is the failure of the small allocation when generating the full record attachment path, and is not evidence of a directory recursive scan. The crash stack is also not sufficient to prove a resident memory leak or specific ROM problem.

## Causes and repair

The database shard only bypasses the one-line size limit of CursorWindow. The original implementation then stitches all parts back into a continuous byte array and keeps all the original text of the same page in List. The tool card displays the summary before it completes the JSON, copies the output string, and encodes the original calculation summary. So the existing UI truncated and file offload occurred too late.

Fix the pattern of retention of historical ownership, paging SQL deweight, ACP identity, and the original original database:

1. Show the read first to get the slice, one by one processing. Large tool records write temporary files directly by 32 KB shards, and calculate SHA-256, after successful content addressing files are published.
2. Extract bounded display fields from file. Limit the size of a single JSON value and give it to Gson; just changing to JsonReader still creates a huge string when `nextString()`. The Oversized field provides a full record attachment entry.
3. The page lookahead reads only the slice and does not recover the invisible record. The tool summary also reads only limited display text. The display projection of the tool record does not rewrite the database; the existing historical interruption normalization is conditionally updated with the corresponding header, and does not cover the original tool, original summary, or model playback data.
4. Other DAO calls that still require a full string use segmented Buffer to eliminate a continuous extended copy of ByteArrayOutputStream. These full reads do not claim to have constant memory; this focus eliminates the problem of the identified display chain.

## Regression verification

Final result: 57 JVM tests (test reactor cap 128 MiB) and 1 adb/Room real machine test all passed, `git diff --check` passed. 16 × 12 MiB of the display projection pressure use case passed; finally, the joint Gradle is verified as `BUILD SUCCESSFUL`.

- Independent JVM repositioning of the original allocation method: 16, each 12 MiB, `-Xmx128m`, and `OutOfMemoryError` appear in Article 9. It repeats the distribution of the distribution of the package `fullText + page.map(hydrate)`, which is not equivalent to the full operation of the repeat user.
- `ConversationEntryTextTest`:UTF-8 sharding boundary, 512 MiB incremental write, missing/transborder sharding, inline byte length, and corouting cancellation.
- `AgentHistoryDisplayProjectionTest`: escape characters and Unicode, nested values and over-deep structure, ACP identity after large fields, preview budget isolation, full file byte and SHA-256, consistent content reuse, write failure cleanup, 16 × 12 MiB history display stress test.
- `ConversationEntryStreamingTest` In the Independence Android Room The database reads more than 4 MiB of tool records to verify the actual shard stream SHA-256The original text after the header status update is unchanged and the expired update is rejected. The test only uses a temporary database and is deleted at the end.

The test equipment is PJD110 / Android API 36, and the reported device is iQOO 9 Pro / API 35; there is no claim to complete the model's long random crash resuming. The existing ClawBot app on the phone is not replaced.

Restricted testing JVM The temporary Gradle init script (not the heap parameter of Gradle daemon):

```groovy
allprojects {
    tasks.withType(Test).configureEach {
        maxHeapSize = '128m'
        maxParallelForks = 1
    }
}
```

```sh
./gradlew --no-daemon -I /tmp/clawbot-issue-538/limited-heap.gradle \
  :baselib:testDebugUnitTest --tests '*ConversationEntryTextTest' \
  :app:testDevelopStandardDebugUnitTest \
  --tests '*AgentHistoryDisplayProjectionTest' \
  --tests '*AgentConversationHistorySupportTest' \
  --tests '*AgentHistoryToolOutputProjectionTest' \
  -Ptarget=lib/main_standard.dart

./gradlew --no-daemon :baselib:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.clawbot.ai.baselib.database.ConversationEntryStreamingTest
```
