# Flutter Boundary clearance and warehouse language statistics (2026-10-21)

This round uses `c6aa104947fc2cd75d4fedcc31e162c8256ce8de` as the pre-cleaning version to remove historical islands outside the original application's reach interface. The actual layout, bubbles, message cards, input boxes, navigation, and ACP reducer are kept at the original owner. This record only proves the clean-up listed below; the performance data is provided by the same machine Profile A/B report, and the number of deletion lines cannot be used as an acceleration ratio.

## Removing the basis

`python3 scripts/audit-flutter-reachability.py --json` starts with `main.dart`, `main_standard.dart` and all files labeled `vm:entry-point`, all URIs of import/export/part, including conditional and deferred imports. The audit conservatively allows comments or strings to produce additional edges, avoiding ignoring a possible reference; this is not a Dart symbol analyzer and cannot be used independently as an automatic deletion authorization.

This round is checked separately:

- Android `App.kt` Only used `FlutterEngineGroup.createAndRunDefaultEngine`;All Dart production inlets are covered and no additional VM entry is available.
- Routing tables, native entry, cross-file strings, test source/fixture, and repository scripts do not load the paths of these islands from the current entry.
- References to old `na_cloud_service.dart` in `/Users/ocean/code/codex` appear only in historical integration documents; existing Na Walk Kotlin ACP/runtime.No changes were made to external repositories or historical documentation.
- The Mem0 editor, StreamingText, permission service, Native Quick Log, widgets, and Na ACP paths that the page actually uses continue to remain.
- `.gitattributes` has not been modified to affect the repository language classification.

| Up to chart indicators | Before cleaning. | After the current round of cleaning. |
| --- | ---: | ---: |
| `ui/lib`Dart file | 412 | 360 |
| Documents accessible from the official entrance | 360 | 360 |
| Disconnecting historical documents | 52 | 0 |
| Deleted historical production source code | 8,262 lines / 246,995 bytes | — |

52 list of files by item (path relative to `ui/lib/` and byte to UTF-8 file bytes):

| Files | Can | Byte |
| --- | ---: | ---: |
| `constants/chatbot/intent_tag_app_map.dart` | 9 | 405 |
| `features/home/pages/chat/mixins/chat_mixins.dart` | 5 | 114 |
| `features/home/pages/chat/utils/stream_text_merge.dart` | 80 | 2,396 |
| `features/home/pages/chat/widgets/tip_messages.dart` | 78 | 2,548 |
| `features/home/pages/command_overlay/constants/messages.dart` | 7 | 305 |
| `features/home/pages/command_overlay/utils/deep_thinking_parser.dart` | 350 | 11,025 |
| `features/home/pages/command_overlay/utils/error_message_formatter.dart` | 106 | 3,116 |
| `features/home/pages/command_overlay/widgets/thinking_animation.dart` | 107 | 2,791 |
| `features/home/pages/logs/quick_logs_page.dart` | 604 | 20,249 |
| `features/home/pages/terms/terms_page.dart` | 31 | 817 |
| `features/load/app_launcher.dart` | 44 | 1,068 |
| `features/load/loading_page.dart` | 258 | 8,107 |
| `features/memory/pages/memory_center/widgets/conversation_heatmap.dart` | 545 | 16,774 |
| `features/memory/pages/memory_detail/memory_detail_page.dart` | 256 | 8,302 |
| `features/memory/pages/memory_detail/widgets/detail_content.dart` | 135 | 4,738 |
| `features/welcome/pages/onboarding/widgets/user_guide_link_row.dart` | 94 | 2,763 |
| `features/welcome/pages/welcome_page/welcome_page.dart` | 220 | 7,496 |
| `features/welcome/pages/welcome_page/widgets/app_selection_bottom_sheet.dart` | 268 | 8,054 |
| `features/welcome/pages/welcome_page/widgets/first_welcome_page.dart` | 60 | 1,597 |
| `features/welcome/pages/welcome_page/widgets/fourth_welcome_page.dart` | 308 | 9,567 |
| `features/welcome/pages/welcome_page/widgets/permission_guide_button.dart` | 54 | 1,432 |
| `features/welcome/pages/welcome_page/widgets/second_welcome_page.dart` | 70 | 1,708 |
| `features/welcome/pages/welcome_page/widgets/termux_guide_bottom_sheet.dart` | 418 | 11,859 |
| `features/welcome/pages/welcome_page/widgets/third_welcome_page.dart` | 86 | 1,993 |
| `features/welcome/state/onboarding_state.dart` | 56 | 2,017 |
| `models/conversation.dart` | 39 | 969 |
| `models/llm_models.dart` | 119 | 3,150 |
| `services/http_handler.dart` | 4 | 138 |
| `services/na_cloud_service.dart` | 449 | 13,927 |
| `services/quick_log_service.dart` | 116 | 3,154 |
| `services/tips_service.dart` | 37 | 1,207 |
| `utils/data_parser.dart` | 578 | 15,001 |
| `utils/http.dart` | 166 | 3,589 |
| `utils/json_util.dart` | 39 | 1,294 |
| `widgets/app_update_banner.dart` | 105 | 3,178 |
| `widgets/auto_invert_icon.dart` | 167 | 4,692 |
| `widgets/blurred_menu_item.dart` | 10 | 276 |
| `widgets/bot_status.dart` | 133 | 3,775 |
| `widgets/bottom_sheet_bg.dart` | 22 | 634 |
| `widgets/context_menu.dart` | 85 | 2,689 |
| `widgets/embedded_terminal_init_overlay.dart` | 113 | 3,214 |
| `widgets/irregular_tag_painter.dart` | 90 | 2,159 |
| `widgets/overlapping_tags.dart` | 143 | 4,187 |
| `widgets/primary_button.dart` | 188 | 5,728 |
| `widgets/record_list.dart` | 40 | 1,264 |
| `widgets/record_list_item.dart` | 162 | 5,142 |
| `widgets/scroll_fade_mask.dart` | 129 | 3,944 |
| `widgets/side_bar_drawer.dart` | 634 | 18,820 |
| `widgets/tips_messages.dart` | 78 | 2,550 |
| `widgets/typewriter_text.dart` | 112 | 2,933 |
| `widgets/typing_indicator.dart` | 16 | 398 |
| `widgets/welcome_place_holder.dart` | 239 | 7,742 |

## Test cleanup

Delete only 7 test files for the island implementation, out of 641 lines:

- `ui/test/features/home/pages/chat/utils/stream_text_merge_test.dart`
- `ui/test/features/home/pages/command_overlay/utils/error_message_formatter_test.dart`
- `ui/test/features/welcome/state/onboarding_state_test.dart`
- `ui/test/services/na_cloud_contract_test.dart`
- `ui/test/services/na_cloud_service_test.dart`
- `ui/test/utils/data_parser_test.dart`
- `ui/test/widgets/app_update_banner_test.dart`

Remove 4 tests of the old MemoryDetailPage from `memory_presentation_test.dart` and retain the light/dark, keyboard, scrolling, commit, and de-reservation of Mem0MemoryEditorSheet; remove only 1 test of the old TypewriterText from `streaming_text_test.dart`, and retain the animations of the current StreamingText, Markdown, Unicode, layout, click and stream snapshot regression. The combined two mixed documents decreased by 141 lines.

Current ACP, session life cycle, chat history, permissions, input boxes, Provider, message cards, and other tests are all retained; other responsibilities migrate the corresponding data assertions to Kotlin instead of deleting the test instead of validation. The test does not enter the official APK, and the deletion of the death test belongs to the maintenance cleanup, which cannot be interpreted as a runtime performance improvement.

## Dependence and native plug-ins

Remove 11 direct dependencies that are not referenced in the official accessibility chart:

`crypto`、`carousel_slider`、`cupertino_icons`、`fluttertoast`、`gradient_borders`、`loading_animation_widget`、`permission_handler`、`qr_flutter`、`riverpod_annotation`、`simple_gradient_text`、`xml`。

where `crypto 3.0.7`, `riverpod_annotation 4.0.6`, and `xml 7.0.1` are still introduced by other reserved dependencies. Lock file without upgrade retention package; fourteen packets that are no longer dependent are removed, and the other three go from direct dependencies to pass dependencies.

Before cleaning up GeneratedPluginRegistrant automatically instantiates FlutterToastPlugin and PermissionHandlerPlugin, even though UI never calls them. After cleaning up, two plugins disappear from the automatic registry and the dependency graph. AndroidManifest has no permissions, either Provider, or Service declaration for both libraries. Existing permissions are still handled by `special_permission.dart -> SpecialPermissionManager.kt`, and toast uses the application of its own components. This reduces the initialization and packaging of plugins that do exist, but the actual time-consuming/memory gains still need to be measured in the same machine.

## Explanation of language statistics

Clean up the original statistics of the Git tracked file:

| Scope | Dart file / byte / line | Kotlin file / byte / line |
| --- | ---: | ---: |
| All `.dart` / `.kt` | 576 / 7,448,060 / 227,231 | 777 / 7,308,913 / 178,885 |
| Test | 164 / 1,845,632 / 56,319 | 251 / 1,689,354 / 41,137 |
| Localized files that have been generated | 3 / 200,144 / 7,166 | 0 |
| The rest of the production source code | 409 / 5,402,284 / 163,746 | 526 / 5,619,559 / 137,748 |

Kotlin The number of productions contains 77 files, 333,733 bytes, and 8,932 lines of embedded ReTerminal; excluded it with 5,285,826 bytes, close to Dart production bytes. This statistic does not identify all sources one by one as their own/third party, and cannot be claimed to be purely self-researched Kotlin according to this.

[Official note from GitHub Linguist](https://github.com/github-linguist/linguist/blob/main/docs/how-linguist-works.md) specifies that the language bar is calculated by the eligible code byte and excludes the generation, third-party, and document files; it is not calculated by the number of rows, runtime time, or architectural responsibilities. [GitHub Documentation](https://docs.github.com/en/repositories/managing-your-repositorys-settings-and-features/customizing-your-repository/about-repository-languages) indicates that statistics push asynchronous updates with the default branch. Therefore, the local original byte is not equal to the current GitHub language bar, and the source code migration should not be aimed at creating a language label.

### Comparison of the final work area

The following is a comparison of the HEAD's Git blob with the currently existing tracked file and the unneglected new file, including this round of new source code and resolication tools, and does not include diagnostic products under `build/`. The byte is the original byte of the file, and the number of lines is the physical line; `.kt` and `.kts` are counted separately. production Excludes `test`, `androidTest`, `integration_test`, generator files and diagnostic tool templates; `.dart` production corresponds to `ui/lib` non-generated files.

| Scope | HEAD File / Byte / Lex | Current file / byte / row | Net change: bytes / rows |
| --- | ---: | ---: | ---: |
| All Dart `.dart` | 576 / 7,448,060 / 227,231 | 519 / 7,176,580 / 218,113 | -271,480 / -9,118 |
| All Kotlin `.kt` | 777 / 7,308,913 / 178,885 | 784 / 7,366,711 / 180,096 | +57,798 / +1,211 |
| Dart production | 409 / 5,402,284 / 163,746 | 357 / 5,135,499 / 154,837 | -266,785 / -8,909 |
| Kotlin production | 526 / 5,619,559 / 137,748 | 529 / 5,651,168 / 138,446 | +31,609 / +698 |
| Dart test | 164 / 1,845,632 / 56,319 | 157 / 1,826,637 / 55,707 | -18,995 / -612 |
| Kotlin test | 251 / 1,689,354 / 41,137 | 255 / 1,715,543 / 41,650 | +26,189 / +513 |
| Dart Generate localization | 3 / 200,144 / 7,166 | 3 / 200,144 / 7,166 | 0 / 0 |
| Dart Diagnostic tool template | 0 / 0 / 0 | 2 / 14,300 / 403 | +14,300 / +403 |
| Kotlin build script `.kts` | 15 / 50,574 / 1,515 | 15 / 50,574 / 1,515 | 0 / 0 |

ReTerminal's `.kt` is 77 files, 333,733 bytes, and 8,932 lines before and after. After excluding ReTerminal, Kotlin production is 5,285,826 → 5,317,435 bytes, 128,816 → 129,514 lines; currently 181,936 bytes are more than Dart production, but the number of rows is still small. If the `.kts` build script is charged to Kotlin, the current total of Kotlin is 7,417,285 bytes, 181,611 lines. The above local statistics do not directly prove that the GitHub language tag for the default branch has been updated.

The final static review is still the official entrance to 360/360. Statistical sinking using the original hidden session and Na owner determination; Room After the query returns, check the owner, Dart returns the `localSummary` without Na on the queuing cross account. SQL's each positive usage, completion fallback, cache-only, and elapsed-week boundaries are consistent with the original Dart rule. The continuous number of days retains the original elapsed-day/DST behavior. No changes were made to the ACP reducer, retry, end-state, or long-term memory interface.

## Review of Orders

This round of review: the figure can be 360/360; targeted analysis of 3 affected test files without problems; A total of 28 tests for the above memory editor, streaming text, and native permission paths have all passed. Production `lib` Total analysis without error, there are still 486 items warning/info, did not expand the cleanup to handle other diagnoses. `.gitattributes` was not changed, clean up the relevant `git diff --check` passed. The first concurrent test encountered an intermediate compilation error in the migration of the statistical service and was re-run after the migration of the file was completed; there is no intermediate failure count as a function regression.

```sh
python3 scripts/audit-flutter-reachability.py --json
cd ui
/Users/ocean/.local/share/flutter/3.47.2/bin/flutter pub get --offline
/Users/ocean/.local/share/flutter/3.47.2/bin/flutter analyze --no-pub \
  --no-fatal-warnings --no-fatal-infos \
  test/features/memory/memory_presentation_test.dart \
  test/widgets/streaming_text_test.dart \
  test/services/permission_service_test.dart
/Users/ocean/.local/share/flutter/3.47.2/bin/flutter test --no-pub \
  test/features/memory/memory_presentation_test.dart \
  test/widgets/streaming_text_test.dart \
  test/services/permission_service_test.dart
```


After the Office XML resolution is migrated to Kotlin, the production layer is removed from the direct dependence of `xml` that has no import; the package can still be introduced by the Flutter SVG tool chain transfer.
