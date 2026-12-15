# ClawBot Long Context 40-Step Long-Term Regression

The test set ID:`clawbot-context-40`. Reuse `verify-agent-user-journey.mjs`, in order in the same isolation simulator, in the same chat:

| Use cases | Step number | Key assertions |
| --- | ---: | --- |
| `clawbot-file-read-regression.en.json` | 16 | HTML Repeated Read, Original Hash, PDF Binary Return, Cancel Continue, Restart |
| `clawbot-context-overflow.en.json` | 17 | Three 20-read tasks, after ordinary messages, unique recording, restart |
| `clawbot-context-summary.en.json` | 7 | The actual generation summary, the tool is not repeated, the checkpoint hash/cutoff/revision is consistent across the restart |

The unified entrance will refuse to cover the old catalogue of evidence; failure is to stop, do not re-send user messages. All three use cases are not enough: the server-side log must contain this runId The actual summary request and the original graph hash check, the old log can not act as a success.

## Prepared

Requires Node.js, Python 3.9+, ADB, an isolated emulator with debug APK installed, and its `run-as`/SQLite test capability. The use case page is in English, ClawBot mode, and the chat is open and idle. Reuse the old stress test chat to cover continuous accumulation; the 40 steps of a new chat is not equal to the heap pressure to reproduce thousands of records in history.

```sh
python3 scripts/fixtures/generate-context-files.py /tmp/oob-context-data
adb -s emulator-5560 shell mkdir -p /data/local/tmp/oob-context-data
adb -s emulator-5560 push /tmp/oob-context-data/large.html /tmp/oob-context-data/notes.txt /tmp/oob-context-data/sample.pdf /tmp/oob-context-data/large.png /data/local/tmp/oob-context-data/
adb -s emulator-5560 shell run-as com.clawbot.ai mkdir -p workspace/oob-file-repro workspace/oob-image-repro
adb -s emulator-5560 shell run-as com.clawbot.ai cp /data/local/tmp/oob-context-data/large.html /data/local/tmp/oob-context-data/notes.txt /data/local/tmp/oob-context-data/sample.pdf workspace/oob-file-repro/
adb -s emulator-5560 shell run-as com.clawbot.ai cp /data/local/tmp/oob-context-data/large.png workspace/oob-image-repro/large.png
```

The generated directory must not exist; `manifest.json` records the length of all inputs with hash. PNG is a deterministic synthetic noise graph, about 17 MB, and does not contain private images. PDF is a binary read sample and is not used to prove PDF rendering capabilities.

Separate terminal starts the existing controlled provider and retains the PID/ terminal supply to close after:

```sh
OOB_FILE_TEST_DIR=/tmp/oob-context-data OOB_FILE_TEST_IMAGE=/tmp/oob-context-data/large.png OOB_FILE_TEST_SERIAL=emulator-5560 node scripts/fixtures/file-read-provider.mjs > /tmp/oob-context-provider.jsonl 2>&1
```

Record the original Provider profileId/modelId of the emulator and then bind the test provider in the isolation emulator:

```sh
adb -s emulator-5560 shell am broadcast -n com.clawbot.ai/.debug.DebugModelProviderConfigReceiver -a com.clawbot.ai.debug.CONFIGURE_MODEL_PROVIDER --es operation configure --es profileId oob-context-regression --es name OOB-Context-Regression --es baseUrl http://10.0.2.2:18769/v1 --es apiKey fixture-not-a-secret --es modelId gpt-4o
```

The configuration result is saved in `files/debug-model-provider-config-result.json` of the app, and the test model is selected in the ClawBot chat after confirming success. Tests retain chat data and do not perform uninstalls or clear data.

## Execute

```sh
node scripts/verify-clawbot-context-suite.mjs --list
OOB_FILE_TEST_PROVIDER_LOG=/tmp/oob-context-provider.jsonl node scripts/verify-clawbot-context-suite.mjs emulator-5560 /tmp/oob-context-run-001
```

The output contains the original set of evidence, the currently running `provider.jsonl`, and the total `result.json`. `--list` Check the list only and clearly mark `executed: false`. After running, use the `bind_existing` operation of the receiver above to recover the previously recorded profileId/modelId, and then turn off the test provider.

## Validation status

- Originally, three sets of 40 steps actually passed on APK `580f93ba9bdfe4fd2d73f6dd441e18e23b5f029c45941252ffe2485f24973d5e`, see [Complete record](context-six-audit-2026-09-08.md); at that time, there were three groups.
- The 3 entry determination tests of `node --test scripts/verify-clawbot-context-suite.test.mjs` passed; data duplication is consistent, PNG CRC and decoded length checks are passed; read three sets of reports and 104 Provider records offline, via a new entry check. This is not a re-run over the operation of the equipment, and the complete equipment of the unified entrance is re-run to be executed.
- The simulator result cannot replace the real machine acceptance, **Authentication of the standby machine**. Do not modify the CI workflow, do not skip the device online for success.
