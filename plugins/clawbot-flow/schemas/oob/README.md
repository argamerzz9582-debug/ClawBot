# ClawBotFlow Shared Schemas

These files are the adapted wire contracts shared by ClawBot and the packaged
ClawBotFlow runtime. The source schema and packaged copy must remain
byte-for-byte identical; provenance records any adaptation from the pinned
upstream engine.

Localized action text is canonical English. The JSON `zh_cn` member is an exact
compatibility mirror of `en_us` for older readers; new text must be edited in
both through the same value. Regenerate and verify the Kotlin contract with
`python3 scripts/generate-oob-action-schema.py --check`.

ClawBot VLM uses these contracts from the built-in Android implementation. Enabling
the capability does not download a plugin archive, Python package, or NumPy wheel.

- `oob_canonical_actions.v1.json`: executable actions as `{tool, args}`.
- `clawbot_flow_canonical_run_log.v1.json`: captured steps as
  `step_index/before_state_id/action/result/after_state_id/metadata`, plus one
  optional `final_state_id`.
- `clawbot_flow_function.v2.json`: reusable Functions with `function_id`,
  `input_schema`, `bindings`, and `steps`; each step references
  `source_state_id`.
- `clawbot_flow_checker_rule.v2.json`: optional Function-local replay rules with
  exactly `source_state_id/action`.
- `clawbot_flow_android_bridge.v2.json`: the Android/Python Bridge API.

`state_id` is the only persisted UI-state reference. RunLogs and Functions do
not embed captured UI evidence. XML, screenshots, hashes, byte counts, and file
paths are Evidence Store implementation details and are resolved by `state_id`
only when transfer or diagnostics need them.
Function files never embed XML or screenshots. The Bridge resolves
`state_id` on demand and must block coordinate actions when state lookup or
OmniTransfer mapping fails; source coordinates must never pass through.

Production writers, compilers, stores, and replay code accept only these
contracts. Historical AndroidWorld data is normalized at its import adapter,
not inside the core runtime.

Canonical Actions use `0..1000` relative coordinates, but the VLM wire boundary
uses raw pixels in the current original device display frame so it matches XML
bounds. `clawbot_flow.vlm_coordinates` is the only VLM conversion owner: it converts
canonical recent-action context to pixels before the call and converts validated
raw-pixel tool arguments back to canonical coordinates after the call. Manual
touch capture performs its raw-pixel-to-canonical conversion when the Action is
created. Screenshot transport resizing never changes the declared VLM coordinate
frame.

Checker rules are authored only during offline RunLog enhancement from an
explicit successful recovery step. The recovery step is omitted from the main
Function path; its `before_state_id` and canonical Action become the rule's
`source_state_id` and `action`. Before each pending formal action, OmniTransfer
first matches each unexecuted rule's source state to the current observation and
then maps its source action. Only a high-confidence page and action match
executes; nonmatching rules remain eligible before later formal actions. There
is no per-rule condition, trigger DSL, step-index trigger, global checker list,
or default recovery rule. Missing evidence produces no Checker.

Android writers persist the canonical five truth fields plus optional
`metadata` directly. Kotlin storage validates the shared contract before every
append or upsert; ClawBotFlow consumes the same persisted schema offline.

RunLog step truth stays in the five required fields. Optional extensions use
only `metadata`; `step_id`, `status`, `thinking`, and `summary` are metadata,
never step-level aliases. Step success is always read from `result.success`.

Canonical action constraints include:

- `oob_canonical_actions.v1.json` is the only action-field rule source.
- Every RunLog and Function action passes through the same schema-driven
  canonical action converter before persistence.
- The converter keeps only arguments whose schema entry does not set
  `persisted: false`; runtime grounding hints such as `target_description`,
  node ids, resource ids, screenshots, and target evidence are never saved.
- There is no separate forbidden-field list or compiler cleanup list.
- Unsupported tools, invalid persisted values, and missing required persisted
  arguments fail conversion; all other non-persisted input is omitted.

The only saved arguments are:

- `click`: `x`, `y`.
- `long_press`: `x`, `y`, optional `duration_ms`.
- `input_text`: `text`.
- `swipe`: `direction`, `x1`, `y1`, `x2`, `y2`, optional `duration_ms`.
- `open_app`: `package_name`.
- `press_key`: `key`.
- `wait`: `duration_ms`.
