import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import { spawn } from 'node:child_process';
import { mkdtemp, rm, writeFile } from 'node:fs/promises';
import os from 'node:os';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import WebSocket from 'ws';

const here = path.dirname(fileURLToPath(import.meta.url));
const serverPath = path.join(here, 'server.mjs');
const children = new Set();

after(() => {
  for (const child of children) {
    if (child.exitCode === null) child.kill('SIGKILL');
  }
});

async function makeTempDirs() {
  const root = await mkdtemp(path.join(os.tmpdir(), 'codex-bridge-test-'));
  const configPath = path.join(root, 'bridge.json');
  await writeFile(configPath, '{}\n', 'utf8');
  return { root, configPath, cwd: path.join(root, 'project') };
}

async function startBridge(args, envOverrides = {}) {
  const env = { ...process.env, CLAWBOT_BRIDGE_INTERACTIVE: '0' };
  delete env.CLAWBOT_BRIDGE_TOKEN;
  delete env.CLAWBOT_BRIDGE_HOST;
  Object.assign(env, envOverrides);
  const child = spawn(
    process.execPath,
    [serverPath, '--no-interactive', ...args],
    { cwd: here, env, stdio: ['ignore', 'pipe', 'pipe'] }
  );
  children.add(child);
  let stdout = '';
  let stderr = '';
  child.stdout.on('data', (chunk) => {
    stdout += chunk;
  });
  child.stderr.on('data', (chunk) => {
    stderr += chunk;
  });
  const exited = new Promise((resolve) => {
    child.on('exit', (code) => resolve(code));
  });
  return {
    child,
    exited,
    stdout: () => stdout,
    stderr: () => stderr,
  };
}

async function waitForPort(bridge, timeoutMs = 10000) {
  const startedAt = Date.now();
  for (;;) {
    const match = bridge
      .stdout()
      .match(/ws:\/\/([0-9a-zA-Z.\[\]:]+):(\d+)\/codex/);
    if (match) return Number(match[2]);
    if (bridge.child.exitCode !== null) {
      throw new Error(
        `bridge exited early (${bridge.child.exitCode})\nstdout:\n${bridge.stdout()}\nstderr:\n${bridge.stderr()}`
      );
    }
    if (Date.now() - startedAt > timeoutMs) {
      throw new Error(
        `bridge did not start in time\nstdout:\n${bridge.stdout()}\nstderr:\n${bridge.stderr()}`
      );
    }
    await new Promise((resolve) => setTimeout(resolve, 40));
  }
}

async function waitForToken(bridge, timeoutMs = 10000) {
  const startedAt = Date.now();
  for (;;) {
    const match =
      bridge.stdout().match(/generated a random bridge token for this run:\s*(\S+)/) ||
      bridge.stdout().match(/Bridge token\s+(\S+)/);
    if (match) return match[1];
    if (Date.now() - startedAt > timeoutMs) {
      throw new Error(`bridge token never printed\nstdout:\n${bridge.stdout()}`);
    }
    await new Promise((resolve) => setTimeout(resolve, 40));
  }
}

function healthUrl(port) {
  return `http://127.0.0.1:${port}/health`;
}

test('fixed token is enforced on HTTP endpoints', async () => {
  const dirs = await makeTempDirs();
  const bridge = await startBridge([
    '--host', '127.0.0.1',
    '--port', '0',
    '--token', 'fixed-test-token',
    '--cwd', dirs.cwd,
    '--config', dirs.configPath,
  ]);
  const port = await waitForPort(bridge);
  const unauthorized = await fetch(healthUrl(port));
  assert.equal(unauthorized.status, 401);
  const authorized = await fetch(healthUrl(port), {
    headers: { authorization: 'Bearer fixed-test-token' },
  });
  assert.equal(authorized.status, 200);
  const payload = await authorized.json();
  assert.equal(payload.authRequired, true);
  bridge.child.kill();
  await bridge.exited;
  await rm(dirs.root, { recursive: true, force: true });
});

test('loopback start without a token auto-generates and enforces one', async () => {
  const dirs = await makeTempDirs();
  const bridge = await startBridge([
    '--host', '127.0.0.1',
    '--port', '0',
    '--cwd', dirs.cwd,
    '--config', dirs.configPath,
  ]);
  const port = await waitForPort(bridge);
  assert.match(bridge.stdout(), /generated a random bridge token/);
  const tokenMatch = await waitForToken(bridge);
  const generated = tokenMatch;
  assert.ok(generated.length >= 32, `token too short: ${generated}`);
  const unauthorized = await fetch(healthUrl(port));
  assert.equal(unauthorized.status, 401);
  const authorized = await fetch(healthUrl(port), {
    headers: { authorization: `Bearer ${generated}` },
  });
  assert.equal(authorized.status, 200);
  bridge.child.kill();
  await bridge.exited;
  await rm(dirs.root, { recursive: true, force: true });
});

test('non-loopback start without a token refuses to boot', async () => {
  const dirs = await makeTempDirs();
  const bridge = await startBridge([
    '--host', '0.0.0.0',
    '--port', '0',
    '--cwd', dirs.cwd,
    '--config', dirs.configPath,
  ]);
  const code = await bridge.exited;
  assert.equal(code, 1);
  assert.match(bridge.stderr(), /Refusing to start without a token on a non-loopback interface/);
  await rm(dirs.root, { recursive: true, force: true });
});

test('--allow-unauthenticated-lan opens without a token', async () => {
  const dirs = await makeTempDirs();
  const bridge = await startBridge([
    '--host', '0.0.0.0',
    '--port', '0',
    '--no-token',
    '--allow-unauthenticated-lan',
    '--cwd', dirs.cwd,
    '--config', dirs.configPath,
  ]);
  const port = await waitForPort(bridge);
  const open = await fetch(healthUrl(port));
  assert.equal(open.status, 200);
  const payload = await open.json();
  assert.equal(payload.authRequired, false);
  bridge.child.kill();
  await bridge.exited;
  await rm(dirs.root, { recursive: true, force: true });
});

test('oversized JSON request bodies are rejected with 413', async () => {
  const dirs = await makeTempDirs();
  const bridge = await startBridge(
    [
      '--host', '127.0.0.1',
      '--port', '0',
      '--token', 'body-limit-token',
      '--cwd', dirs.cwd,
      '--config', dirs.configPath,
    ],
    { CLAWBOT_BRIDGE_MAX_JSON_BYTES: '2048' }
  );
  const port = await waitForPort(bridge);
  const response = await fetch(`http://127.0.0.1:${port}/fs/write`, {
    method: 'POST',
    headers: {
      'content-type': 'application/json',
      authorization: 'Bearer body-limit-token',
    },
    body: JSON.stringify({ path: 'big.txt', content: 'A'.repeat(4096) }),
  });
  assert.equal(response.status, 413);
  bridge.child.kill();
  await bridge.exited;
  await rm(dirs.root, { recursive: true, force: true });
});

test('cross-origin WebSocket upgrades are rejected with 403', async () => {
  const dirs = await makeTempDirs();
  const bridge = await startBridge([
    '--host', '127.0.0.1',
    '--port', '0',
    '--token', 'ws-origin-token',
    '--cwd', dirs.cwd,
    '--config', dirs.configPath,
  ]);
  const port = await waitForPort(bridge);
  const socket = new WebSocket(`ws://127.0.0.1:${port}/codex`, {
    headers: { Origin: 'http://evil.example' },
  });
  const result = await new Promise((resolve, reject) => {
    const timer = setTimeout(() => reject(new Error('upgrade was not rejected')), 5000);
    socket.on('unexpected-response', (_request, response) => {
      clearTimeout(timer);
      resolve(response.statusCode);
    });
    socket.on('open', () => {
      clearTimeout(timer);
      reject(new Error('cross-origin upgrade unexpectedly opened'));
    });
    socket.on('error', (error) => {
      clearTimeout(timer);
      reject(error);
    });
  });
  assert.equal(result, 403);
  bridge.child.kill();
  await bridge.exited;
  await rm(dirs.root, { recursive: true, force: true });
});

test('WebSocket hello requires the correct token', async () => {
  const dirs = await makeTempDirs();
  const bridge = await startBridge([
    '--host', '127.0.0.1',
    '--port', '0',
    '--token', 'ws-hello-token',
    '--cwd', dirs.cwd,
    '--config', dirs.configPath,
  ]);
  const port = await waitForPort(bridge);
  const socket = new WebSocket(`ws://127.0.0.1:${port}/codex`);
  const { message, closeCode } = await new Promise((resolve, reject) => {
    const timer = setTimeout(() => reject(new Error('hello handshake timed out')), 5000);
    socket.on('open', () => {
      socket.send(JSON.stringify({ type: 'hello', token: 'wrong-token' }));
    });
    socket.on('message', (data) => {
      const parsed = JSON.parse(data.toString('utf8'));
      if (parsed.type === 'hello') {
        clearTimeout(timer);
        resolve({ message: parsed, closeCode: null });
      }
    });
    socket.on('close', (code) => {
      clearTimeout(timer);
      resolve({ message: null, closeCode: code });
    });
    socket.on('error', reject);
  });
  if (message) {
    assert.equal(message.ok, false);
    assert.equal(message.message, 'unauthorized');
  } else {
    assert.fail(`expected unauthorized hello reply, got close ${closeCode}`);
  }
  const closed = await new Promise((resolve) => {
    if (socket.readyState === WebSocket.CLOSED) resolve(1008);
    else socket.on('close', (code) => resolve(code));
  });
  assert.equal(closed, 1008);
  bridge.child.kill();
  await bridge.exited;
  await rm(dirs.root, { recursive: true, force: true });
});

test('WebSocket connections must complete hello before a timeout', async () => {
  const dirs = await makeTempDirs();
  const bridge = await startBridge(
    [
      '--host', '127.0.0.1',
      '--port', '0',
      '--token', 'ws-timeout-token',
      '--cwd', dirs.cwd,
      '--config', dirs.configPath,
    ],
    { CLAWBOT_BRIDGE_HELLO_TIMEOUT_MS: '500' }
  );
  const port = await waitForPort(bridge);
  const socket = new WebSocket(`ws://127.0.0.1:${port}/codex`);
  const closeCode = await new Promise((resolve, reject) => {
    const timer = setTimeout(() => reject(new Error('hello timeout never fired')), 5000);
    socket.on('open', () => {
      // Send nothing: the pre-hello timer must terminate the connection.
    });
    socket.on('close', (code) => {
      clearTimeout(timer);
      resolve(code);
    });
    socket.on('error', reject);
  });
  assert.equal(closeCode, 4008);
  bridge.child.kill();
  await bridge.exited;
  await rm(dirs.root, { recursive: true, force: true });
});
