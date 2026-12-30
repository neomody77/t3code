// @effect-diagnostics nodeBuiltinImport:off
import * as NodeFSP from "node:fs/promises";
import * as NodeOS from "node:os";
import * as NodePath from "node:path";
import * as HostProcess from "@t3tools/shared/HostProcess";
import { afterEach, describe, expect, it, vi } from "vite-plus/test";
import { buildTailcatPairingLink, parseReadyLine, startTailcatHelper } from "./helper.ts";

const temporary: string[] = [];
afterEach(async () => {
  vi.unstubAllEnvs();
  await Promise.all(
    temporary.splice(0).map((path) => NodeFSP.rm(path, { recursive: true, force: true })),
  );
});

async function executable(body: string) {
  const directory = await NodeFSP.mkdtemp(
    NodePath.join(NodeOS.tmpdir(), "t3-tailcat-helper-test-"),
  );
  temporary.push(directory);
  const binaryPath = NodePath.join(directory, "helper");
  await NodeFSP.writeFile(binaryPath, `#!/usr/bin/env node\n${body}`);
  await NodeFSP.chmod(binaryPath, 0o700);
  return { binaryPath, stateDir: NodePath.join(directory, "private"), targetPort: 43210 };
}

it("retains the case-sensitive secret address through the App link query", () => {
  const link = new URL(
    buildTailcatPairingLink({
      address: "tcAbC_XyZ+123=",
      servicePort: 3773,
      environmentId: "env-1",
      pairingCode: "one+time/code",
    }),
  );
  expect(link.protocol).toBe("t3lite:");
  expect(link.hostname).toBe("tailcat");
  expect(link.searchParams.get("address")).toBe("tcAbC_XyZ+123=");
  expect(link.searchParams.get("pairingCode")).toBe("one+time/code");
  expect(link.searchParams.get("port")).toBe("3773");
});

it("rejects malformed or unexpected readiness without including its contents", () => {
  for (const line of [
    "tcDoNotLog",
    '{"type":"ready","address":"tcDoNotLog","servicePort":22}',
    '{"type":"ready","address":"https://invalid","servicePort":3773}',
  ]) {
    try {
      parseReadyLine(line, 3773);
      throw new Error("accepted");
    } catch (error) {
      expect(error).toBeInstanceOf(Error);
      expect((error as Error).message).not.toContain("tcDoNotLog");
      expect((error as Error).message).not.toBe("accepted");
    }
  }
  expect(parseReadyLine('{"type":"status"}', 3773)).toBeUndefined();
});

describe.skipIf(HostProcess.Platform.defaultValue() === "win32")("helper process ownership", () => {
  it("keeps stdin open, handles split JSON, sends loopback-only configuration and closes idempotently", async () => {
    vi.stubEnv("T3CODE_PRIVATE_TEST_SECRET", "not-for-the-helper");
    const input = await executable(`
const readline = require('node:readline');
if (process.env.T3CODE_PRIVATE_TEST_SECRET) process.exit(20);
readline.createInterface({input:process.stdin}).on('line', line => {
 const value=JSON.parse(line);
 if(value.type==='close') process.exit(0);
 if(value.target!=='127.0.0.1:43210'||value.servicePort!==3773) process.exit(21);
 process.stdout.write('{"type":"rea');
 setImmediate(()=>process.stdout.write('dy","address":"tcAbCXyZ","servicePort":3773}\\n'));
});`);
    const helper = await startTailcatHelper(input);
    try {
      expect(helper.ready).toEqual({ address: "tcAbCXyZ", servicePort: 3773 });
    } finally {
      await Promise.all([helper.close(), helper.close()]);
    }
    await helper.exited;
  });

  it("fails promptly when the executable exits without a readiness message", async () => {
    const input = await executable("process.exit(2);");
    await expect(startTailcatHelper(input)).rejects.toThrow("stopped before becoming ready");
  });

  it("terminates a helper which emits malformed readiness", async () => {
    const input = await executable(
      "process.stdout.write('private-not-json\\n'); process.stdin.resume();",
    );
    await expect(startTailcatHelper(input)).rejects.toThrow("Invalid Tailcat helper response");
  });

  it("rejects a cancelled acquisition before spawning", async () => {
    const input = await executable("process.stdin.resume();");
    const controller = new AbortController();
    controller.abort();
    await expect(startTailcatHelper({ ...input, signal: controller.signal })).rejects.toThrow(
      "cancelled",
    );
  });
});
