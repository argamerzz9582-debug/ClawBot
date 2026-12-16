# Offline English localization pipeline

This directory contains the reproducible, syntax-aware migration used to replace user-facing and documentation Chinese prose with English without rewriting protocol values, compatibility fixtures, regular expressions, or generated localizations.

## Safety model

- `policy.json` lists protected artifacts, coupled classifier calls, and structured-file value keys.
- `collect_localization.py` uses Tree-sitter for Dart/Kotlin, AST tokenization for Python, and structured parsers for JSON/XML/Markdown. Every edit records an exact source span and lossless placeholder tokens.
- `baseline_overrides.json` contains reviewed whole-literal pairs from the original bilingual localizer. `manual_overrides.json` contains additional reviewed raw-source to masked-English pairs. Override values must use `__PH0__`, `__PH1__`, … for source tokens; the collector can deterministically bind legacy single `%s`/`{count}` targets.
- `translate_worker.mjs` translates only remaining prose with pinned offline Bergamot models. Markdown links, emphasis, inline code, tables, HTML tags, identifiers, assignments, and mostly-English operational prompts are structurally protected. HTML marker fallback is intentionally unsupported.
- `translation_audit.py` rejects missing/reordered structure, glued interpolation identifiers, residual CJK/fullwidth punctuation, damaged English prompts, and suspicious truncation. `apply_localization.py` runs this gate, verifies every exact span, renders all files in memory, validates JSON/XML, and only then writes.
- `nmt_cache.json` is keyed by the SHA-256-derived unit ID and also stores the exact masked source, so stale cache entries cannot be applied. It is checked in to make the migration resumable and reproducible without committing model weights.

Tree-sitter validation is a grammar regression check, not a substitute for Flutter/Dart analysis or Kotlin compilation.

## Reproduce

```bash
python3 -m pip install --target /tmp/clawbot-ts-python \
  tree-sitter tree-sitter-dart tree-sitter-kotlin
python3 scripts/localization/prepare_nmt.py

PYTHONPATH=/tmp/clawbot-ts-python:scripts/localization \
  python3 scripts/localization/collect_localization.py \
  --output /tmp/clawbot-plan.json

node scripts/localization/translate_worker.mjs \
  --plan /tmp/clawbot-plan.json \
  --cache scripts/localization/nmt_cache.json \
  --workers 2

PYTHONPATH=scripts/localization \
  python3 scripts/localization/audit_localization.py \
  --plan /tmp/clawbot-plan.json \
  --cache scripts/localization/nmt_cache.json

PYTHONPATH=scripts/localization \
  python3 scripts/localization/apply_localization.py \
  --plan /tmp/clawbot-plan.json \
  --cache scripts/localization/nmt_cache.json \
  --check
```

Remove `--check` to apply transactionally, or pass `--output-root /tmp/clawbot-mirror` to write a sparse disposable mirror. Never apply a plan after editing any covered file without recollecting exact spans.

### Test descriptions and coupled UI assertions

Do **not** apply a blanket `--include-tests` plan. Test bodies intentionally contain CJK width/grapheme fixtures, malformed Markdown, replay payloads, and legacy-Chinese compatibility inputs. After the production pass reaches zero units, collect with `--include-tests` (which also exposes deferred outer interpolations), then filter it against the exact applied production plan:

```bash
PYTHONPATH=/tmp/clawbot-ts-python:scripts/localization \
  python3 scripts/localization/filter_test_plan.py \
  --plan /tmp/clawbot-plan-with-tests.json \
  --production-plan /tmp/clawbot-production-plan.json \
  --output /tmp/clawbot-safe-test-plan.json
```

The filter passes through non-test edits (including newly exposed outer interpolations), comments, and direct first-argument `test`/`testWidgets`/`group` descriptions. A test string otherwise has to be a reviewed override or an exact production unit, and **every** occurrence of that unit in the test file must be a UI/assertion role. Each source literal is also atomic. These rules prevent translating only the expectation half of a legacy-input probe or one line of a multiline fixture. Audit and check the filtered plan with the same commands above before applying it. Run `--root` against the exact pre-apply source tree whenever filtering an existing plan.

## Tests

```bash
PYTHONPATH=/tmp/clawbot-ts-python:scripts/localization \
PYTHONPATH=scripts/localization \
  python3 -m unittest -v scripts/localization/test_localization.py
# Requires: pip install tree_sitter tree_sitter_dart tree_sitter_kotlin
python3 scripts/localization/audit_tree_sitter.py
```

Model provenance: `@langle/mt-zh-en@2026.1207.0` and `@browsermt/bergamot-translator@0.4.9`. The model installer verifies every part and assembled file against the package manifest's SHA-256 digests.

## Final migration status, intentional Chinese remnants, and verification limits

- A fresh production collection after the migration reports **0 pending units / 0 edits**. `audit_tree_sitter.py` reports **0 grammar regressions** across every changed Dart/Kotlin file relative to its original HEAD path (a fixed set of files with inherited Tree-sitter grammar limitations is unchanged from HEAD).
- **Intentional non-test Chinese retained:** Na's `[附件]` wire compatibility marker (covered by `scripts/na_attachment_contract.test.mjs`); legacy-Chinese alias/stage/error matchers used to read previously persisted data or older runtimes; genuine WeChat app/button labels in `skills/wechat.json`; CJK width/grapheme fixtures; bilingual Android accessibility label matchers (`停止`, `发送`, `全选`, etc.) for Chinese-locale test devices; Chinese intent keywords in `.github/workflows/codex-bot.yml`; and frozen historical performance/provenance evidence.
- **Preserved test fixtures:** `filter_test_plan.py` deliberately keeps mixed-role and partial literals where a Chinese string is injected by the test and rendered verbatim (chat/tool titles, memory values, error passthrough, legacy-input probes). Four obsolete-label `findsNothing` assertions (`使用`, `官方 Agent`, `设置思考强度`, `使用自己的 API Key`) are intentionally left in Chinese as "no legacy Chinese UI" guards.
- **Test reconciliation beyond exact units:** partial `textContaining` assertions, ARB-backed labels, and labels whose original English already existed in HEAD bilingual helpers (`_text`/`_t`/`onbTr`/ternaries) were reconciled separately against each test's imported production widgets and the author-written English branch, with every replacement verified to exist in shipped production text.
- **CI-verified reconciliation (GitHub Actions):** Flutter/Dart and Android/Gradle toolchains are unavailable in the migration sandbox, so Pull Request CI is the execution environment. Its first run exposed seven Dart compile errors from helper collapsing (a dropped `version!` null assertion, `$prefix${…}` flattened into `$prefixUpdate`/`$prefixVersion`, and four no-op `LegacyTextLocalizer` calls in `home_drawer` part files) plus a stale Pi ACP Android installer digest; those prevented 127 test suites from loading. A follow-up pass fixed all seven, regenerated the Pi bundle (`npm run package:android`), audited all 1,405 changed Dart/Kotlin/shell files for further `$var`-absorption (none), and reconciled the remaining product-vs-test expectations directly against shipped English strings and native `EmbeddedTerminalSetupManager` messages (including ARB labels that used to resolve through the removed `app_zh.arb`, run-header/status tables, and `BotStatus`'s original `Thought complete`/`Thought for …` wording). Genuine mixed-role fixtures that inject and assert the same Chinese text (chat/tool titles, memory values, WeChat labels, legacy-input probes) remain intentionally preserved. Offline Bergamot output can still contain occasional awkward wording in long prose; obvious defects found during review (`1 of documents`, `by file`, `Renaming of documents`, `$minutes in $remainingSeconds seconds`, the ClawBotFlow enhancement prompt) were corrected by hand.
