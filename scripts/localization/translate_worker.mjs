#!/usr/bin/env node
/** Resumable, offline Chinese->English Bergamot runner with lossless prose masking. */
import fs from 'node:fs';
import path from 'node:path';
import {pathToFileURL} from 'node:url';

const args = process.argv.slice(2);
function option(name, fallback) {
  const i = args.indexOf(name);
  return i >= 0 ? args[i + 1] : fallback;
}
const planPath = option('--plan');
const cachePath = option('--cache');
const forceIdsPath = option('--force-ids');
const modelDir = option('--model-dir', '/tmp/clawbot-nmt/model');
const bergamotModule = option('--bergamot', '/tmp/clawbot-nmt/node_modules/@browsermt/bergamot-translator/translator.js');
const workerCount = Number(option('--workers', '2'));
const {BatchTranslator, TranslatorBacking} = await import(pathToFileURL(bergamotModule).href);
if (!planPath || !cachePath) {
  throw new Error('usage: translate_worker.mjs --plan PLAN --cache CACHE [--force-ids FILE] [--workers 2]');
}

const MODEL_ID = '@langle/mt-zh-en@2026.1207.0+bergamot@0.4.9';
const ORIGIN = `${MODEL_ID}+segmented-v3`;
const HAN_RE = /[\u3400-\u9fff\uf900-\ufaff]/u;
const plan = JSON.parse(fs.readFileSync(planPath, 'utf8'));
const forceIds = new Set(forceIdsPath ? JSON.parse(fs.readFileSync(forceIdsPath, 'utf8')) : []);
let cache = fs.existsSync(cachePath)
  ? JSON.parse(fs.readFileSync(cachePath, 'utf8'))
  : {version: 1, model: MODEL_ID, entries: {}};
if (!cache.entries) cache = {version: 1, model: MODEL_ID, entries: cache};
if (cache.model && cache.model !== MODEL_ID) throw new Error(`cache model mismatch: ${cache.model}`);
cache.model = MODEL_ID;

function saveCache() {
  fs.mkdirSync(path.dirname(cachePath), {recursive: true});
  const tmp = `${cachePath}.tmp`;
  fs.writeFileSync(tmp, JSON.stringify(cache));
  fs.renameSync(tmp, cachePath);
}
function arrayBuffer(filename) {
  const buffer = fs.readFileSync(path.join(modelDir, filename));
  return buffer.buffer.slice(buffer.byteOffset, buffer.byteOffset + buffer.byteLength);
}
class LocalBacking extends TranslatorBacking {
  async loadModelRegistery() { return [{from: 'zh', to: 'en', files: {}}]; }
  async loadTranslationModel() {
    return {
      model: arrayBuffer('model.zhen.intgemm.alphas.bin'),
      shortlist: arrayBuffer('lex.50.50.zhen.s2t.bin'),
      vocabs: [arrayBuffer('vocab.zhen.spm')],
      config: {
        'gemm-precision': 'int8shiftAlphaAll',
        'beam-size': 1,
        'max-length-break': 128,
        'mini-batch-words': 1024,
      },
    };
  }
}

function markerIds(text, max = Number.POSITIVE_INFINITY) {
  return Array.from(text.matchAll(/__PH(\d+)__/g), m => Number(m[1]))
    .filter(id => id < max)
    .sort((a, b) => a - b);
}
function withoutMarkers(text) {
  return text.replace(/__PH\d+__/g, '');
}
function markerError(source, target, max = Number.POSITIVE_INFINITY) {
  const expected = markerIds(source, max);
  const actual = markerIds(target, max);
  if (JSON.stringify(expected) !== JSON.stringify(actual)) {
    return `markers expected=${expected} actual=${actual}`;
  }
  if (markerIds(target).some(id => id >= max)) return 'unexpanded internal marker';
  if (HAN_RE.test(target)) return 'residual Han';
  const plain = withoutMarkers(target);
  if (/__PH|PH__|_PH\d/i.test(plain)) return 'mutated marker text';
  if (/[A-Za-z]_{4,}|_{4,}[A-Za-z]/.test(plain)) return 'suspicious underscore run';
  if (/[\u0000-\u0008\u000b\u000c\u000e-\u001f]/.test(plain)) return 'control character';
  return null;
}
function lengthError(source, target) {
  const han = Array.from(source).filter(c => HAN_RE.test(c)).length;
  if (!han) return null;
  const letters = (withoutMarkers(target).match(/[A-Za-z]/g) ?? []).length;
  const minimum = Math.max(1, Math.floor(han * 0.75));
  return letters < minimum ? `translation too short: Han=${han} letters=${letters}` : null;
}
function hasMissingCounts(source, target, regex, normalize = value => value) {
  const expected = new Map();
  for (const match of source.matchAll(regex)) {
    const key = normalize(match[1] ?? match[0]);
    expected.set(key, (expected.get(key) ?? 0) + 1);
  }
  const actual = new Map();
  for (const match of target.matchAll(regex)) {
    const key = normalize(match[1] ?? match[0]);
    actual.set(key, (actual.get(key) ?? 0) + 1);
  }
  for (const [key, count] of expected) if ((actual.get(key) ?? 0) < count) return true;
  return false;
}
function structuralError(source, target, max, tokens = []) {
  const basic = markerError(source, target, max) ?? lengthError(source, target);
  if (basic) return basic;
  if (source.split('**').length !== target.split('**').length) return 'Markdown bold delimiter count';
  const sourceLinks = (source.match(/\]\(__PH\d+__\)/g) ?? []).length;
  const targetLinks = (target.match(/\]\(__PH\d+__\)/g) ?? []).length;
  if (sourceLinks !== targetLinks) return `Markdown links ${sourceLinks} != ${targetLinks}`;
  if (source.split('**').length % 2 === 1) {
    const parts = target.split('**');
    for (let i = 1; i < parts.length; i += 2) {
      if (!parts[i] || parts[i] !== parts[i].trim()) return 'Markdown bold whitespace';
    }
  }
  const camel = /(?<![A-Za-z0-9_])(?:[a-z][A-Za-z0-9_]*[A-Z][A-Za-z0-9_]*|[A-Z]{2,}[A-Za-z0-9]*[a-z][A-Za-z0-9_]*)(?![A-Za-z0-9_])/g;
  const dotted = /(?<![A-Za-z0-9_])([A-Za-z_][A-Za-z0-9_]*(?:\.[A-Za-z0-9_]+)+)(?![A-Za-z0-9_])/g;
  if (hasMissingCounts(withoutMarkers(source), withoutMarkers(target), camel) ||
      hasMissingCounts(withoutMarkers(source), withoutMarkers(target), dotted)) return 'identifier mutation';
  const han = Array.from(source).filter(c => HAN_RE.test(c)).length;
  const asciiLetters = (withoutMarkers(source).match(/[A-Za-z]/g) ?? []).length;
  if (asciiLetters > Math.max(48, han * 4) &&
      hasMissingCounts(withoutMarkers(source), withoutMarkers(target), /[A-Za-z][A-Za-z0-9'-]{3,}/g, word => word.toLowerCase())) {
    return 'mixed English mutation';
  }
  const ticks = text => Array.from(text.matchAll(/__PH(\d+)__/g), match => tokens[Number(match[1])] ?? '')
    .filter(token => /^`+$/.test(token));
  if (JSON.stringify(ticks(source)) !== JSON.stringify(ticks(target))) return 'code span delimiter order';
  const htmlEvents = text => Array.from(text.matchAll(/__PH(\d+)__/g), match => {
    const found = /^<(\/?)([A-Za-z][A-Za-z0-9-]*)\b[^>]*>$/.exec(tokens[Number(match[1])] ?? '');
    return found ? `${found[1]}${found[2].toLowerCase()}` : null;
  }).filter(Boolean);
  if (JSON.stringify(htmlEvents(source)) !== JSON.stringify(htmlEvents(target))) return 'HTML tag order';
  if ((source.match(/\n/g) ?? []).length !== (target.match(/\n/g) ?? []).length) return 'newline count';
  if (source.split('\n').some(line => line.trimStart().startsWith('|')) &&
      (source.match(/\|/g) ?? []).length !== (target.match(/\|/g) ?? []).length) return 'Markdown table pipes';
  return null;
}

const PUNCTUATION = new Map(Object.entries({
  '，': ',', '。': '.', '：': ':', '；': ';', '！': '!', '？': '?',
  '（': '(', '）': ')', '【': '[', '】': ']', '、': ',',
  '“': '"', '”': '"', '‘': "'", '’': "'",
  '／': '/', '～': '~', '％': '%', '＃': '#', '＠': '@', '＋': '+', '＝': '=', '｜': '|', '　': ' ',
}));
function normalizeTarget(value) {
  let target = Array.from(value, c => PUNCTUATION.get(c) ?? c).join('');
  target = target
    .replace(/[ \t]+/g, ' ')
    .replace(/\s+([,.;:!?])/g, '$1')
    .replace(/\(\s+/g, '(')
    .replace(/\s+\)/g, ')')
    .replace(/\]\s+\((?=\s*__PH\d+__\s*\))/g, '](')
    .replace(/\b([aA]) (AI|AOT|APK|ADB|API|ART|ARM64|FPS|HTTP|HTTPS|ID|LLM|MCP|OOM|SHA|SSH|SSE|SDK)\b/g,
      (_whole, article, acronym) => `${article === 'A' ? 'An' : 'an'} ${acronym}`)
    .replace(/\bimpersing\b/gi, 'impersonating');
  target = target.split(/(`+[^`\n]*`+)/).map((part, index) => index % 2
    ? part
    : part.replace(/([,;:])(?=[A-Za-z"'])/g, '$1 ')).join('');
  return target.trim();
}

const backing = new LocalBacking({pivotLanguage: null});
const translator = new BatchTranslator({workers: workerCount, batchSize: 16, pivotLanguage: null}, backing);
const pair = {from: 'zh', to: 'en'};
const buffers = await backing.getTranslationModel(pair);
for (let i = 0; i < workerCount; i++) {
  const worker = await backing.loadWorker();
  await worker.exports.loadTranslationModel(pair, buffers);
  translator.workers.push({...worker, idle: true});
  console.log(`NMT_WORKER_READY index=${i}`);
}
async function rawTranslate(text) {
  const result = await translator.translate({...pair, text, html: false, qualityScores: false});
  return result.value?.target?.text ?? result.target.text;
}

const TECH_RE = /(?:UIAutomator|OpenClaw|Landlock|bubblewrap|rootfs|Gson|Termux|[Pp]root|WebChat|QuickLog|EventChannel|Sliver|FrameTiming|ViewModel|Room|SQLite|DEX|AOT|R8|APK|ADB|JVM|HTTP|HTTPS|SSH|CLI|SDK|JSON|URL|UTF-8|SHA-256|Node\.js|npm|pnpm|git|tar|apt-get|Linux|WebSocket|SSE|MCP|TTS|LLM|FPS|OOM|PID|UID|ABI|ARM64|arm64-v8a|emulator|UI|DB|ID)(?![A-Za-z0-9_])/y;
const CAMEL_RE = /(?:[a-z][A-Za-z0-9_]*[A-Z][A-Za-z0-9_]*|[A-Z]{2,}[A-Za-z0-9]*[a-z][A-Za-z0-9]*)/y;
const DOTTED_RE = /[A-Za-z_][A-Za-z0-9_]*(?:\.[A-Za-z0-9_]+)+/y;
const ASSIGNMENT_RE = /[A-Za-z_][A-Za-z0-9_.-]*=(?:__PH\d+__|[A-Za-z0-9_./:+${}-]+)/y;
const VERSION_RE = /(?:v?\d+\.\d+(?:\.\d+){0,3}|\d{4}-\d{2}-\d{2})/y;
const DOC_REF_RE = /\[[A-Za-z_][A-Za-z0-9_.]*\]/y;
const MARKER_AT_RE = /__PH\d+__/y;
const CHINESE_SPAN_RE = /[\u3400-\u9fff\uf900-\ufaff](?:[\u3400-\u9fff\uf900-\ufaff0-9 \t]*[\u3400-\u9fff\uf900-\ufaff0-9])?/g;
// Small isolated UI/formatting labels are unreliable in a compact general NMT
// model. These are exact, unambiguous phrases, never broad word substitutions.
const FIXED_PHRASES = new Map([
  ['正在分析记录…', 'Analyzing recording...'],
  ['正在分析记录...', 'Analyzing recording...'],
  ['加粗', 'bold'],
  ['斜体', 'italic'],
  ['删除线', 'strikethrough'],
]);
const SHORT_PROSE_FALLBACKS = new Map([
  ['解析', 'parsing'],
]);
const FIXED_PHRASE_RE = new RegExp(
  Array.from(FIXED_PHRASES.keys(), value => value.replace(/[.*+?^${}()|[\]\\]/g, '\\$&'))
    .sort((a, b) => b.length - a.length).join('|'),
  'g',
);

async function translateUnitRobust(unit) {
  const originalCount = unit.tokens.length;
  let nextExtra = originalCount;
  const extraDefs = new Map();
  function opaque(expansion) {
    const id = nextExtra++;
    extraDefs.set(id, expansion);
    return `__PH${id}__`;
  }
  function expandExtras(text) {
    let result = text;
    for (let pass = 0; pass < 24; pass++) {
      let changed = false;
      result = result.replace(/__PH(\d+)__/g, (whole, rawId) => {
        const id = Number(rawId);
        if (!extraDefs.has(id)) return whole;
        changed = true;
        return extraDefs.get(id);
      });
      if (!changed) return result;
    }
    throw new Error('cyclic internal marker expansion');
  }
  async function mapMatches(text, regex, mapper) {
    let output = '';
    let cursor = 0;
    for (const match of text.matchAll(regex)) {
      output += text.slice(cursor, match.index);
      output += await mapper(match);
      cursor = match.index + match[0].length;
    }
    return output + text.slice(cursor);
  }
  async function prepareMarkdown(text, depth) {
    if (depth > 6) return text;
    // text_mask splits a Chinese inline-code label into two backtick tokens so
    // its label can be translated. Translate the inner label, then make the
    // complete code span opaque again before exposing the surrounding prose.
    let prepared = await mapMatches(text, /(__PH(\d+)__)([^\n]*?)(__PH(\d+)__)/g, async match => {
      const open = unit.tokens[Number(match[2])];
      const close = unit.tokens[Number(match[5])];
      if (!/^`+$/.test(open ?? '') || open !== close) return match[0];
      const inner = HAN_RE.test(match[3]) ? await translateFragment(match[3], depth + 1) : match[3];
      if (/[`\n]/.test(inner)) return match[0];
      // Keep the original delimiter markers inside the opaque expansion so
      // final unit validation still sees every collector-owned placeholder.
      return opaque(`${match[1]}${inner}${match[4]}`);
    });
    prepared = await mapMatches(prepared, /(!?)\[([^\]\n]*)\]\((__PH\d+__)\)/g, async match => {
      const label = HAN_RE.test(match[2]) ? await translateFragment(match[2], depth + 1) : match[2];
      return opaque(`${match[1]}[${label}](${match[3]})`);
    });
    prepared = await mapMatches(prepared, /\*\*([^*\n]+?)\*\*/g, async match => {
      const inner = HAN_RE.test(match[1]) ? await translateFragment(match[1], depth + 1) : match[1];
      // A model often absorbs a following Chinese full stop into bold. Keep
      // terminal punctuation outside unless the source bold actually had it.
      if (!/[.!?,;:。！？，；：]$/.test(match[1])) {
        const pulled = inner.match(/^(.*?)([.!?,;:])$/);
        if (pulled) return opaque(`**${pulled[1]}**${pulled[2]}`);
      }
      return opaque(`**${inner}**`);
    });
    // Preserve unmatched delimiters, table separators, and line prefixes too;
    // never let NMT invent or rewrite Markdown structure.
    prepared = prepared.replaceAll('**', () => opaque('**'));
    prepared = prepared.replaceAll('|', () => opaque('|'));
    prepared = prepared.replace(/={3,}/g, run => opaque(run));
    prepared = prepared.replace(/^(\s*)((?:[-*+]|\d+[.)])\s+|#{1,6}\s+|>+\s*)/gm,
      (_whole, indent, prefix) => indent + opaque(prefix));
    return prepared;
  }

  function maskAndCompact(text) {
    const items = [];
    function textPart(value) {
      if (!value) return;
      if (items.at(-1)?.type === 'text') items.at(-1).value += value;
      else items.push({type: 'text', value});
    }
    function atom(expansion) {
      if (items.at(-1)?.type === 'atom') items.at(-1).value += expansion;
      else items.push({type: 'atom', value: expansion});
    }
    let cursor = 0;
    while (cursor < text.length) {
      MARKER_AT_RE.lastIndex = cursor;
      const marker = MARKER_AT_RE.exec(text);
      if (marker) {
        atom(marker[0]);
        cursor += marker[0].length;
        continue;
      }
      const boundary = cursor === 0 || !/[A-Za-z0-9_]/.test(text[cursor - 1]);
      let matched = '';
      if (boundary) {
        for (const regex of [DOC_REF_RE, ASSIGNMENT_RE, DOTTED_RE, CAMEL_RE, TECH_RE, VERSION_RE]) {
          regex.lastIndex = cursor;
          const match = regex.exec(text);
          if (match) { matched = match[0]; break; }
        }
      }
      if (matched) {
        atom(opaque(matched));
        cursor += matched.length;
      } else {
        textPart(text[cursor]);
        cursor++;
      }
    }
    const definitions = [];
    let masked = '';
    for (const item of items) {
      if (item.type === 'text') masked += item.value;
      else {
        masked += `__PH${definitions.length}__`;
        definitions.push(item.value);
      }
    }
    return {masked, definitions};
  }
  function restoreLocal(text, definitions) {
    return text.replace(/__PH(\d+)__/g, (whole, rawId) => {
      const value = definitions[Number(rawId)];
      if (value === undefined) throw new Error(`unknown local marker ${whole}`);
      return value;
    });
  }
  async function translatePlainProse(text) {
    if (!HAN_RE.test(text)) return text;
    const leading = text.match(/^\s*/)[0];
    const trailing = text.match(/\s*$/)[0];
    const core = text.slice(leading.length, text.length - trailing.length);
    if (!core) return text;
    try {
      const translated = (await rawTranslate(core)).trim();
      const invalid = markerError('', translated) ?? lengthError(core, translated);
      if (invalid) throw new Error(invalid);
      return leading + translated + trailing;
    } catch (error) {
      // Long prose without placeholders can still exceed the model's reliable
      // window. Split at clause boundaries before reporting a hard failure.
      if (core.length < 90) {
        const reviewed = SHORT_PROSE_FALLBACKS.get(core);
        if (reviewed) return leading + reviewed + trailing;
        throw error;
      }
      const parts = core.split(/(?<=[，,、；;])/u);
      if (parts.length < 2) throw error;
      let recovered = '';
      for (const part of parts) recovered += await translatePlainProse(part);
      return leading + recovered + trailing;
    }
  }
  async function translateBySpans(masked, definitions) {
    // Chinese `A 的 B` becomes English `A's B`. Keeping this small piece of
    // English scaffolding out of the tiny-fragment translator avoids outputs
    // such as `A the B` when whole-sentence marker translation was rejected.
    masked = masked.replace(/(__PH\d+__)\s*的\s*(?=__PH\d+__)/g, "$1's ");
    let output = '';
    let cursor = 0;
    for (const match of masked.matchAll(/__PH(\d+)__/g)) {
      output += await translatePlainProse(masked.slice(cursor, match.index));
      output += definitions[Number(match[1])];
      cursor = match.index + match[0].length;
    }
    output += await translatePlainProse(masked.slice(cursor));
    return output;
  }
  async function translateCore(core) {
    // Preserve possessive direction explicitly; compact NMT models can invert
    // `A 的 B` into `A of B` when both operands are opaque markers.
    core = core.replace(/(__PH\d+__)\s*的\s*(?=__PH\d+__)/g, "$1's ");
    const {masked, definitions} = maskAndCompact(core);
    const han = Array.from(core).filter(c => HAN_RE.test(c)).length;
    const asciiLetters = (withoutMarkers(core).match(/[A-Za-z]/g) ?? []).length;
    const mostlyEnglish = asciiLetters > Math.max(48, han * 4);
    if (mostlyEnglish) {
      // Preserve every existing English byte and translate only the isolated
      // Chinese label/span. Sending the whole mixed sentence to NMT can drop
      // words or split long test/identifier names even when markers survive.
      return mapMatches(core, CHINESE_SPAN_RE, async match => opaque(await translatePlainProse(match[0])));
    }
    const hasHtml = unit.tokens.some(token => /^<\/?[A-Za-z]/.test(token));
    if (!hasHtml) {
      try {
        const raw = (await rawTranslate(masked)).trim();
        const invalid = markerError(masked, raw) ?? lengthError(masked, raw);
        if (!invalid) return restoreLocal(raw, definitions);
      } catch {
        // Fall through to marker-free prose spans below.
      }
    }
    return translateBySpans(masked, definitions);
  }

  function splitLong(piece) {
    if (piece.length <= 420) return [piece];
    const result = [];
    let remaining = piece;
    while (remaining.length > 420) {
      const window = remaining.slice(0, 380);
      const cut = Math.max(window.lastIndexOf('，'), window.lastIndexOf(','), window.lastIndexOf('；'));
      if (cut < 100) break;
      result.push(remaining.slice(0, cut + 1));
      remaining = remaining.slice(cut + 1);
    }
    if (remaining) result.push(remaining);
    return result;
  }
  function sentences(text) {
    const rough = [];
    let start = 0;
    let i = 0;
    while (i < text.length) {
      MARKER_AT_RE.lastIndex = i;
      const marker = MARKER_AT_RE.exec(text);
      if (marker) { i += marker[0].length; continue; }
      const c = text[i];
      const englishPeriod = c === '.' && /\s/.test(text[i + 1] ?? '') && !/\d/.test(text[i - 1] ?? '');
      if (c === '\n' || /[。！？!?；;]/u.test(c) || englishPeriod) {
        rough.push(text.slice(start, i + 1));
        start = i + 1;
      }
      i++;
    }
    if (start < text.length) rough.push(text.slice(start));
    return rough.flatMap(splitLong);
  }
  function isWordToken(token) {
    if (!token || token.startsWith('\\') || /^<[^>]+>$/.test(token)) return false;
    return /[A-Za-z0-9$%]/.test(token);
  }
  function normalizeMarkerBoundaries(text) {
    let output = '';
    let cursor = 0;
    let tickOpen = false;
    for (const match of text.matchAll(/__PH(\d+)__/g)) {
      const id = Number(match[1]);
      const token = unit.tokens[id] ?? extraDefs.get(id) ?? '';
      output += text.slice(cursor, match.index);
      const ticks = /^`+$/.test(token);
      const word = isWordToken(token);
      if ((word || (ticks && !tickOpen)) && /[A-Za-z0-9]$/.test(output)) output += ' ';
      output += match[0];
      const rest = text.slice(match.index + match[0].length);
      const next = rest[0] ?? '';
      const adjacent = /^__PH(\d+)__/.exec(rest);
      const adjacentToken = adjacent ? (unit.tokens[Number(adjacent[1])] ?? extraDefs.get(Number(adjacent[1])) ?? '') : '';
      if ((word || (ticks && tickOpen)) && (/[A-Za-z0-9]/.test(next) || (adjacent && isWordToken(adjacentToken)))) output += ' ';
      if (ticks) tickOpen = !tickOpen;
      cursor = match.index + match[0].length;
    }
    let result = output + text.slice(cursor);
    result = result.replace(/^(__PH\d+__\s+)(Specifies|Returns|Uses|Is|Are|Was|Were|Has|Have|Controls|Defines|Indicates|Provides|Represents|Must|Should|Can|Will|Sets|Gets|Adds|Removes|Contains|Determines|Checks|Creates|Deletes|Reads|Writes)\b/,
      (_whole, prefix, verb) => prefix + verb.toLowerCase());
    return result;
  }
  async function translateFragment(text, depth = 0) {
    let prepared = text.replace(FIXED_PHRASE_RE, phrase => opaque(FIXED_PHRASES.get(phrase)));
    prepared = await prepareMarkdown(prepared, depth);
    const pieces = sentences(prepared);
    const translatedPieces = [];
    for (const piece of pieces) {
      const leading = piece.match(/^\s*/)[0];
      const trailing = piece.match(/\s*$/)[0];
      const core = piece.slice(leading.length, piece.length - trailing.length);
      if (!core || !HAN_RE.test(core)) {
        translatedPieces.push(piece);
        continue;
      }
      translatedPieces.push(leading + await translateCore(core) + trailing);
    }
    let joined = '';
    for (let piece of translatedPieces) {
      if (joined && !/\s$/.test(joined) && !/^\s/.test(piece) && /[,.!?;:]$/.test(joined) && !/^[,.!?;:)\]]/.test(piece)) {
        joined += ' ';
      }
      if (/;\s*$/.test(joined)) piece = piece.replace(/^([A-Z][a-z])/, (_m, head) => head[0].toLowerCase() + head.slice(1));
      joined += piece;
    }
    const bounded = normalizeMarkerBoundaries(joined);
    const expanded = expandExtras(bounded);
    const target = normalizeTarget(expanded);
    const invalid = structuralError(text, target, originalCount, unit.tokens);
    if (invalid) throw new Error(`segmented translation ${invalid}: ${target.slice(0, 300)}`);
    return target;
  }
  return translateFragment(unit.source);
}

const pending = plan.units.filter(unit => {
  if (unit.override) {
    cache.entries[unit.id] = {source: unit.source, target: unit.override, origin: 'reviewed-override'};
    return false;
  }
  if (forceIds.has(unit.id)) return true;
  const old = cache.entries[unit.id];
  if (old && old.source === unit.source && old.origin !== 'reviewed-override' &&
      !structuralError(unit.source, old.target, unit.tokens.length, unit.tokens)) return false;
  return true;
});
saveCache();
console.log(`NMT_START units=${plan.units.length} pending=${pending.length} cached=${plan.units.length - pending.length} forced=${forceIds.size} workers=${workerCount}`);

const errors = [];
let completed = 0;
const windowSize = workerCount * 32;
try {
  for (let offset = 0; offset < pending.length; offset += windowSize) {
    const window = pending.slice(offset, offset + windowSize);
    const results = await Promise.allSettled(window.map(translateUnitRobust));
    for (let i = 0; i < results.length; i++) {
      const unit = window[i];
      const result = results[i];
      if (result.status !== 'fulfilled') {
        errors.push({id: unit.id, source: unit.source, error: String(result.reason?.stack ?? result.reason)});
      } else {
        cache.entries[unit.id] = {source: unit.source, target: result.value, origin: ORIGIN};
      }
      completed++;
    }
    saveCache();
    console.log(`NMT_PROGRESS done=${Math.min(offset + window.length, pending.length)}/${pending.length} errors=${errors.length}`);
  }
} finally {
  await translator.delete();
  saveCache();
}
if (errors.length) {
  const errorPath = `${cachePath}.errors.json`;
  fs.writeFileSync(errorPath, JSON.stringify(errors, null, 2) + '\n');
  console.error(`NMT_FAIL errors=${errors.length} report=${errorPath}`);
  process.exitCode = 1;
} else {
  fs.rmSync(`${cachePath}.errors.json`, {force: true});
  console.log(`NMT_DONE translated=${completed} entries=${Object.keys(cache.entries).length} errors=0`);
}
await new Promise(resolve => process.stdout.write('', resolve));
process.exit(process.exitCode ?? 0);
