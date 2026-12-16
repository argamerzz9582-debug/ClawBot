# Chat Data Responsibilities Migration and Long Record Performance

Follow-up [Real Machine Profile Testing](testing/chat-history-device-performance-2026-09-23.md) to locate the full number of historical broadcasts and paging layout spikes after writing; [Repair and retesting](testing/chat-history-optimization-2026-09-23.md) has significantly reduced the time to save and turn the page slow frame when there are no WebChat subscribers. The following "not yet true machine verification" describes the verification status at the time of completion of the migration.

Compared to the baseline `92af786b7`, the production Dart code decreased by **3,223 lines**, and the production Kotlin code increased by **1,173 lines**. Statistics contain this new file, do not contain tests, documents, and generate files; the Dart reduction includes the migration of responsibilities and the deletion of duplicate implementations that have failed.

Existing bubbles, Markdown, avatar, tool cards, folding, animation, and scrolling controls continue to be rendered by Flutter. Kotlin is responsible for historical import and compatible decoding, Room query, session management, persistence selection, export, and linked data services. Flutter preserves the display model, existing ACP view projection, interaction state, line-level notification, and submitting the change message to the native channel adaptation. No second set of ACP reducer, event stream, retry, or final protocol was added.

## Responsibilities of the relocation

| Responsibilities | Kotlin implementation | Changes to Flutter |
| --- | --- | --- |
| Old Historical Recovery, JSON Frame and field compatibility, placeholder filtering | `LegacyConversationHistory`、`AgentConversationHistoryRepository` | Remove old parsing code from historical services and message models |
| Remote bridge history unpacking, de-merger, command output decoding, image attachment analysis | `RemoteHistoryCompatibility`、`RemoteHistoryUserContent` | Delete `remote_codex_history_items.dart` and image content parser; receiving standardized items |
| Session list sorting, filtering, paging, latest session reading | `ConversationDao.getDisplayPage`、`ConversationDomainService` | Sort or slice in Dart after no longer full read |
| Session renaming, archiving, recovery, deletion/hidden coordination | `ConversationUiActions` | Interface commit action, handled by existing native ACP owner and historical services |
| Current/Recent Thread Selection, Old Hidden List Compatibility, Cross-Engine Read | `ChatConversationPreferences` | Remove Dart SharedPreferences Data Management |
| Copy and JSON export | `ConversationTranscript` | Natively generated text, Flutter calls existing copy/share interactions; no longer build an entire display model for export |
| Link recognition, HTML metadata, HTTP, cache and concurrent request merges | `ChatLinkPreviewRepository` | Receive only loaded/successful/failed data and update the original card |

Remote history compatible processing only available `session/load` / `session/resume` Return to the boundary run, no consumption or rewrite in real time `session/update` Activity rounds are not judged by historical fields. Removed the old tool reducer auxiliary file and the corresponding duplication, and the real-time UI still uses the original `AgentEventReducer`.

## Actual changes in long-recorded processing

- Room 18 → 19 Adds the `(conversationId, createdAt, id)` index, which is reserved for the original record. Logical messages are de-pagined in SQL as they are, avoiding moving the entire content before slicing.
- Old SharedPreferences snapshots are imported in the native background; there is already a Room record priority. Only after the transaction is successful delete the corresponding old snapshot, the import with explicit cleaning serial, corrupted or failed write data is maintained to recover.
- Page cursor `nextOffset` Pushes up as consumed storage lines, not affected by empty message filtering.
- The nested data that shows the model is immutable, and the submitted object retains only weak references. Streaming updates only sequence and transfer change rows, removing the all-time JSON encoding and SHA-256 summary calculations. Failure to submit does not confirm, follow-up can be retryed.
- Timeline is indexed once by run ID; message listeners and list key Find multiple-use indexes. Remote history is no longer completely parsed for `messageCount`.
- When the old UI snapshot updates the metadata, the top, archive, custom title, etc. retain the latest value within the DAO transaction to avoid the read and write gap overwriting the user action.
- Link asynchronous backfill to check the current thread/mode and message object; the new conversation can still complete the preview when it obtains the native ID from a temporary state, and the navigation or streaming update is not overwritten by the old result.

## Local measurement

The first round of timeline measurements uses the same message object, performs 5 times on baseline and modified true `buildAgentRunTimelineEntries` each, takes the median, and checks the entry order. The environment is macOS, Flutter 3.47.2 with Dart, JIT mode.

| Sample | Before optimization | After optimization |
| --- | ---: | ---: |
| 1,000 round text timeline grouping | 24.929 ms | 3.190 ms |
| 5,000 round text timeline grouping | 559.048 ms | 4.288 ms |
| 10,000 round text timeline grouping | 1,954.606 ms | 7.477 ms |
| SQLite first read 51 (current round of retest) | 56.04 ms | 0.21 ms |

Added write-to-work tests: 10,000 messages, 2 KiB each, updated 20 times after the first submission; in fact, only **20 times**. `toJson` is called again and the **20 Articles** change message is sent. The directional test takes about 30 ms, and the last full set of tests runs in parallel 41 ms; time-consuming does not act as an assertion that is susceptible to the state of the machine. The original implementation reseries and calculates the summary on each save of 10,000 rows.

SQLite Tests the SQL and actual migration index statements that execute the production DAO, each session contains 10,000 logical ID, three compatibility mode records, and other sessions and hidden events. Verify that all 200 pages are missing and no duplicates, and the query plan no longer uses temporary sorting trees; in addition, verify that the session list is filtered before the paging, pattern alias, and sorting order.

The above are local logic, data processing and widget verification. Not yet tested. Android True machine first frame, frame rate, memory peak or pixel-by-pixel screenshot consistency; no APK was built or installed.

## Verification

- Kotlin JVM:185 tests passed, covering new services, historical repositories, compatibility processing, order, ACP request boundaries, and session creation.
- Flutter: A total of 1,245 tests passed, including asynchronous backfilling of pages, sidebars, message cards, ACP lifecycle, native service boundaries, and new dialog link previews.
- Remote history: 9 groups of Dart output curing as shared fixture, the import result verified by Kotlin, and the corresponding card and text display continued by Flutter.
- SQLite: 3 tests passed.
- The existing Node history paging terminal state presentation contract test passed.
- Flutter analyze without error; the project still has warning/info, which does not expand the scope of modification to deal with unrelated diagnoses.
- `git diff --check` by passing.

Re-testing orders:

```bash
cd ui
flutter test --no-pub
flutter analyze --no-pub --no-fatal-warnings --no-fatal-infos
cd ..
./gradlew --no-daemon --no-parallel :app:testDevelopStandardDebugUnitTest \
  --tests 'com.clawbot.ai.agent.ChatLinkPreviewRepositoryTest' \
  --tests 'com.clawbot.ai.agent.ChatConversationPreferencesTest' \
  --tests 'com.clawbot.ai.agent.ConversationUiActionsTest' \
  --tests 'com.clawbot.ai.agent.runtime.RemoteHistoryCompatibilityTest' \
  --tests 'com.clawbot.ai.agent.LegacyConversationHistoryTest' \
  --tests 'com.clawbot.ai.agent.AgentConversationHistoryRepositoryTest' \
  --tests 'com.clawbot.ai.agent.AgentConversationHistorySupportTest' \
  --tests 'com.clawbot.ai.agent.ConversationSnapshotOrderingTest' \
  --tests 'com.clawbot.ai.agent.runtime.AcpLegacyCompatibilityAdapterTest' \
  --tests 'com.clawbot.ai.agent.runtime.AgentRuntimeProtocolPayloadTest' \
  --tests 'com.clawbot.ai.webchat.WebConversationCreationTest'
python3 scripts/test-chat-history-query.py
node --test --test-name-pattern='every persisted history page' scripts/agent_runtime_capability_contract.test.mjs
```
