import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import test from "node:test";

test("Na attachment composer preserves the non-localized wire marker", () => {
  const source = readFileSync(
    new URL(
      "../app/src/main/java/com/clawbot/ai/agent/runtime/NaCloudAttachments.kt",
      import.meta.url,
    ),
    "utf8",
  );
  assert.match(source, /paths\.map \{ "\[附件\] \$it" \}/);
  assert.doesNotMatch(source, /\[Annex\]/);
  assert.doesNotMatch(source, /The annex cannot exceed/);
});
