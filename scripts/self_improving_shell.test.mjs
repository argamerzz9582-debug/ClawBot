import assert from "node:assert/strict";
import { cpSync, mkdtempSync, readFileSync, rmSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { spawnSync } from "node:child_process";
import test from "node:test";

const HAN = /[\u3400-\u9fff\uf900-\ufaff]/;
const skillSource = new URL(
  "../app/src/main/assets/builtin_skills/self-improving-agent/",
  import.meta.url,
);

test("self-improving shell writes English logs and promotes English and legacy entries", (t) => {
  const temp = mkdtempSync(join(tmpdir(), "clawbot-self-improving-"));
  t.after(() => rmSync(temp, { recursive: true, force: true }));
  const skillRoot = join(temp, "self-improving-agent");
  cpSync(skillSource, skillRoot, { recursive: true });
  const script = join(skillRoot, "scripts", "clawbot_auto_log.sh");
  const data = join(skillRoot, "data");
  const run = (...args) => {
    const result = spawnSync("sh", [script, ...args], { encoding: "utf8" });
    assert.equal(result.status, 0, result.stderr);
    assert.doesNotMatch(result.stdout + result.stderr, HAN);
    return result.stdout;
  };

  run("init");
  assert.match(run("status"), /Mode: skill[\s\S]*Base path:/);
  run("learning", "Prefer explicit timeouts", "Retry only idempotent requests");
  run("error", "Missing required field", "Schema rejected path");
  run("feature", "Export lessons", "Users need portable backups");

  const learningsPath = join(data, "LEARNINGS.md");
  const errorsPath = join(data, "ERRORS.md");
  const featuresPath = join(data, "FEATURE_REQUESTS.md");
  const learnings = readFileSync(learningsPath, "utf8");
  const errors = readFileSync(errorsPath, "utf8");
  const features = readFileSync(featuresPath, "utf8");
  for (const content of [learnings, errors, features]) {
    assert.doesNotMatch(content, HAN);
    assert.match(content, /\*\*Status\*\*: pending/);
  }
  assert.match(learnings, /### Summary[\s\S]*### Details[\s\S]*### Suggested action\n\(Pending\)/);
  assert.match(errors, /### Summary[\s\S]*### Suggested fix\n\(Pending\)[\s\S]*### Metadata/);
  assert.match(features, /### Requested capability[\s\S]*### User context[\s\S]*### Complexity/);

  const learningId = learnings.match(/## \[(LRN-[^\]]+)\]/)?.[1];
  assert.ok(learningId);
  run("promote", learningId);
  const promotedLearning = readFileSync(learningsPath, "utf8");
  assert.match(promotedLearning, /\*\*Status\*\*: promoted/);
  assert.match(promotedLearning, /\*\*Promoted to\*\*: /);
  assert.match(promotedLearning, /### Resolution\n- \*\*Resolved at\*\*: /);
  assert.match(readFileSync(join(data, "public", "LEARNINGS.md"), "utf8"), new RegExp(learningId));

  const legacyId = "ERR-20260101-AAA";
  writeFileSync(errorsPath, [
    "# Errors",
    "",
    `## [${legacyId}] terminal_execute`,
    "",
    "**\u72b6\u6001**: pending",
    "",
    "### \u6458\u8981",
    "command not found: foo",
    "",
    "### \u5efa\u8bae\u4fee\u590d",
    "\uff08\u5f85\u8865\u5145\uff09",
    "",
    "---",
    "",
  ].join("\n"));
  run("promote", legacyId);
  const migratedLegacy = readFileSync(errorsPath, "utf8");
  assert.match(migratedLegacy, /\*\*Status\*\*: promoted/);
  assert.doesNotMatch(migratedLegacy, /\*\*Status\*\*: promoted[\s\S]*\*\*\u72b6\u6001\*\*: pending/);
  assert.match(migratedLegacy, /\*\*Promoted to\*\*: /);
  assert.match(migratedLegacy, /### Resolution\n- \*\*Resolved at\*\*: /);
  assert.match(readFileSync(join(data, "public", "ERRORS.md"), "utf8"), new RegExp(legacyId));

  const missingValue = spawnSync("sh", [script, "--base"], { encoding: "utf8" });
  assert.equal(missingValue.status, 1);
  assert.equal(missingValue.stderr.trim(), "Missing value for --base");
});
