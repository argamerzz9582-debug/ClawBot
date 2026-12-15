# Native group regression after life cycle repair

2026-09-09, perform an existing entry in the integration tree:

```sh
JAVA_HOME='/Applications/Android Studio.app/Contents/jbr/Contents/Home' PATH='/tmp/oob-flutter-3.47.2/bin:'"$PATH" bash scripts/test-agent-runtime.sh --skip-flutter --skip-webchat --live
```

True API credentials are provided by an existing environment and are not written to the test record. The full script is continuous this time, exit code 0.

| Inspections | Results |
| --- | --- |
| Node protocol, Provider, Test Scripting Contract | 88 by |
| Python Final State Observer | 29 to pass. |
| Python init Assertions, Context Checkpoints | 8 + 5 by |
| Python Subprocess Identity Observer, Host Stop | 9 + 2 by |
| App Agent/ACP native testing | 77 test classes, 708 passes, 0 failures/errors/skps; this actual operation |
| baselib Shizuku Binding | 3 have already been adopted; this round of Gradle is UP-TO-DATE, not run again |
| The real GLM-5.1 API | Model List and Dialogue Completed |

The native range is maintained by `scripts/test-agent-runtime.sh` and contains contextual budget/compression, files and images, tool parameters, endpoints, model rejection/streaming failure, MCP, Session configuration/closure/delete/delete/cancellation, history, and binding. It is not all tests across the entire warehouse, nor can it be proven that all the UI operations that can be triggered have been accepted.

Evidence: `artifacts/integrated-native-current-20260909/` preserves the results of each native test case; when copying, remove system-out/system-err, manifest saves the original XML SHA-256 and the test count. The previous failure was not rewritten as success.

This round does not run Flutter, WebChat, other Harness CLI, nor does it rebuild or install APK; these must refer to their own independent results. The real API smoke is not equal to the complete model failure scene, and the evidence of the user process can not replace the acceptance of physical equipment. The DSH sandbox still fails. **To be verified by the real machine, the overall goal is not completed.**
