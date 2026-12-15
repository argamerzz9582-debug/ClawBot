# ClawBot Real API Automatic compression regression

Use existing `verify-agent-user-journey.mjs` and App UI; do not inject model replies, do not call manual compact, do not change the history database.

Preparation conditions:

- Specify an isolation emulator or an authorized real machine, and ClawBot chat is open and idle, using the actual provider configured by the user. This is emulator-45562, GLM-5.1.
- Log the original threshold for the session and set to 32000 by the contextular ring length. At the end, the original value is restored by the same UI.
- `/workspace/oob-file-repro/large.html` is an existing desensitized ASCII pressure sample, covering at least 61 65,536 character pages; the original document may not be modified by this test. Do not replace it with private documents.
- English UI, the host is the same as the device time. Use a new catalogue of evidence each time. Keep the original Provider configuration and authorization, do not clear the data.

Implementation:

```sh
node scripts/verify-agent-user-journey.mjs emulator-45562 scripts/fixtures/agent-user-journeys/clawbot-live-auto-compact-60.en.json /tmp/oob-auto-60-unique-run
node scripts/verify-agent-user-journey.mjs emulator-45562 scripts/fixtures/agent-user-journeys/clawbot-live-auto-resume.en.json /tmp/oob-auto-resume-unique-run
```

Complete the first group and start the second group. If you observe the timeout, check the existing rounds, and you can't re-insert the task as a retry. The input tool is typed by character, and the input time is not an app first token delay.

The first set of 8 steps requires: a single send, 60 times and only 60 original file reads, offset continuous, officially completed, summary cutoff later than the user record and points to the completed tool group, the App restart before and after the checkpoint is consistent. A stronger summary of the original 20-page use case assertion and failure record retention; 20 pages may not be sufficient to produce a summary of the same task after being saved outside the main text of the tool, without claiming that the automatic compression failure is invalid.

The second set of 4 steps requires: send a continuous read request in the same chat after restart, actually only call file_read, the original file path is unchanged, offset is 3932160, officially completed. The new message does not directly provide a path or offset, but mentions the previous 60-page task; this proves that the renewal behavior does not mean verifying the quality of all abstract semantics or body understanding.

2026-09-09 Actual results: The first group 8/8, the second group 4/4 are all running through, the evidence is `artifacts/auto-compaction-60-20260909/`. The two groups were not spelled into a 12-step operation report. This time, there is no product code modification, and the physical equipment acceptance is still **Authentication of the standby machine**.
