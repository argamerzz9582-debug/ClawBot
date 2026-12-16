# Flutter and Kotlin responsibilities

Flutter Retain views, interactions, animations, localization, and display status; Kotlin Management Android Data access, file resolution, statistical aggregation, and native task scheduling. The interface returns the display data required by the page, and does not require the page to obtain the entire library record before calculating the result.

```mermaid
flowchart TD
    View[Flutter pages and existing widgets] --> Adapter[Thin service adapters and display DTOs]
    Adapter --> Channel[Existing MethodChannel request boundary]
    Channel --> Statistics[UsageStatisticsService]
    Channel --> Office[OfficeDocumentPreviewRepository]
    Channel --> Scheduler[Existing WorkspaceScheduledTaskScheduler]
    Statistics --> Conversation[ConversationDomainService visibility policy]
    Statistics --> Database[baselib DatabaseHelper and Room queries]
    Conversation --> Database
    Office --> Files[Background on-demand ZIP entry reads and SAX parsing]
```

## Data responsibilities

| Path | Kotlin duties | Flutter duties |
| --- | --- | --- |
| Conversational Activity Chart | Effective session lightweight projection, hiding and account attribution, daily count, and consecutive days | Original date range construction, DTO reception, heat map and animation |
| Token Chart | Room Group by week and model, rule by row fallback rule, model ID composition, cache total, and sort | Week start construction, display DTO, tyllip, tooltip, and formatting |
| Office Preview | Read ZIP entries on demand, complete decoding single entry XML, SAX Extract all paragraphs/tables/slides | Original Chinese and English case, full display DTO, existing preview components |
| Scheduled tasks | Native scheduling, repeat rules, execution, and ACP access | Submit already sync/upsert/delete command |

This round of centralized processing statistics, Office, unattable old implementations and timed task dead branches, did not remove all Dart network and cache logic. `models_dev_catalog_service.dart`'s HTTP The list reads,ETag/TTL Memory and persistent caches are still there. Flutter Network response and cache directory resolution has passed `compute` implementation; interface preferences, page status, localization, and display DTO also continue to be maintained by Flutter. `ChatConversationRuntimeCoordinator` and the unique `AgentEventReducer` are still responsible for the ACP message identity, merge, and display projection. Therefore, the result of this round is that these data heat paths are sinking and the responsibilities converge, and cannot be called the whole project Dart, which is only pure layout.

Room is still encapsulated by `baselib`, and `app` does not directly depend on the Room implementation type. The statistical query does not change the database schema, and does not copy the title, summary, or body to the statistical DTO. Na sessions follow the hidden and account access policies of `ConversationDomainService`; native and Flutter isolates the account switching during asynchronous reading, respectively.

The statistical chart is still Flutter By origin `DateTime`/`Duration` The rules give the range and the starting point of the week. Kotlin According to the same elapsed-time boundary, retain daylight saving time, complete Token fallback, non-positive Token filtering, cache independent accumulation, and future records of the week.

Office does not truncate or reduce the speed of display content in exchange. Each file channel retains one parsing license, and multiple inline documents are queuing for parsing; the permission wait and ZIP/XML parsing is executed in the native background. SAX processes only the node structure of the current paragraph, row, or shared string for the time of processing, avoiding retaining the entire XML DOM.

This is not a full-process parsing or constant memory scheme for the byte stream: each ZIP entry that is read will still be read and decoded as an XML string, and generate the string required for a blank compatibility processing. The results are extracted and all paragraphs, table rows, and slides are preserved. The complete results are still passed to Flutter by MethodChannel, and Dart retains the display of DTO, localization, and rendering, so channel encoding, DTO allocation, and interface drawing are still costly. It is not possible to claim a drop in peak memory simply by processing migration to the background or using SAX; memory conclusions need to be measured independently. The test covers all content, order, sparse columns, special blanks, UTF-8, XML text and entity compatibility, and subsequent requests after queuing cancellation.

## The existing boundary of ACP

This round of data refactoring does not change `Conversation -> ACP Session -> Turn -> Item`.

- Conversation persistence is managed by Room, `ConversationDomainService`, and `AgentConversationHistoryRepository`.
- The ACP transmission and official session/prompt lifecycle are still managed by the existing native runtime.
- Flutter's `ChatConversationRuntimeCoordinator` and unique `AgentEventReducer` continue to project official updates; they contain identity attribution, message merge, and display status, and cannot be reduced because the code is large and has another reducer.
- Timing tasks are adapted to delete only the untastible Dart Timer/execution branch after native scheduling constant activation, and does not introduce another task initiation or end-state path.

## Maintenance and verification

The new data processing is first to find the existing owner. Reuse of existing services and channels; leave the query, complete file resolution, and batch aggregation in the Kotlin data layer, leaving color, copy, graphics, layout, and interaction in Flutter. You cannot delete the necessary ACP display projection into redundant code in order to change the GitHub language classification migration view.

`scripts/audit-flutter-reachability.py` can check the Dart file that is disconnected from the entry. It is a conservative file-dependent graph that still needs to be checked for native entry, conditional import, string references, tests, and fixtures before deletion. Effective regression testing should be migrated to the new owner of the responsibilities; delete only the exclusive test of the failure implementation.

The reuse machine diagnostic process is shown in [Isolation performance probe](../scripts/performance/dart-kotlin-boundary/README.md). Its independent package, old implementation reference and synthetic data are only used for verification, and the official entry is still `ui/lib/main_standard.dart`.
