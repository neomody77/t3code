// Tailcat's long-lived JSON-lines IPC needs an open stdin and explicit process ownership.
// @effect-diagnostics nodeBuiltinImport:off
import * as NodeChildProcess from "node:child_process";
import * as NodeFS from "node:fs";
import * as NodePath from "node:path";
import * as Effect from "effect/Effect";
import * as Fiber from "effect/Fiber";
import * as NodeURL from "node:url";
import * as HostProcess from "@t3tools/shared/HostProcess";

export const TAILCAT_SERVICE_PORT = 3773;
const MAX_LINE_BYTES = 32_768;

export interface TailcatReady {
  readonly address: string;
  readonly servicePort: number;
}

export interface TailcatHelper {
  readonly ready: TailcatReady;
  readonly exited: Promise<void>;
  readonly close: () => Promise<void>;
}

export function resolveTailcatBinary(): string {
  const hostPlatform = HostProcess.Platform.defaultValue();
  const architecture = HostProcess.Architecture.defaultValue();
  const executablePath = HostProcess.ExecutablePath.defaultValue();
  const args = HostProcess.Arguments.defaultValue();
  const name = hostPlatform === "win32" ? "t3-tailcat.exe" : "t3-tailcat";
  const configured = HostProcess.Environment.defaultValue().T3CODE_TAILCAT_BIN;
  if (configured) {
    if (!NodePath.isAbsolute(configured) || !NodeFS.existsSync(configured)) {
      throw new Error("T3CODE_TAILCAT_BIN must name an existing absolute executable path.");
    }
    return configured;
  }
  const platform = hostPlatform === "win32" ? "windows" : hostPlatform;
  const arch = architecture === "x64" ? "amd64" : architecture;
  const candidates = [
    NodePath.join(NodePath.dirname(executablePath), "libexec", name),
    NodePath.join(NodePath.dirname(executablePath), "..", "libexec", name),
    ...(args[1] ? [NodePath.join(NodePath.dirname(args[1]), "libexec", name)] : []),
    NodeURL.fileURLToPath(
      new URL(`../../../../packages/tailcat/bin/${platform}-${arch}/${name}`, import.meta.url),
    ),
  ];
  const binary = candidates.find((candidate) => NodeFS.existsSync(candidate));
  if (!binary)
    throw new Error(
      "Tailcat helper is missing. Build or install the Tailcat-enabled distribution first.",
    );
  return binary;
}

export function parseReadyLine(line: string, expectedPort: number): TailcatReady | undefined {
  let value: unknown;
  try {
    value = JSON.parse(line);
  } catch {
    throw new Error("Invalid Tailcat helper response.");
  }
  if (typeof value !== "object" || value === null || !("type" in value)) {
    throw new Error("Invalid Tailcat helper response.");
  }
  if (value.type !== "ready") return undefined;
  if (
    !("address" in value) ||
    typeof value.address !== "string" ||
    !/^tc[A-Za-z0-9_+/=-]+$/.test(value.address) ||
    value.address.length > 16_384 ||
    !("servicePort" in value) ||
    value.servicePort !== expectedPort
  ) {
    throw new Error("Invalid Tailcat helper readiness response.");
  }
  return { address: value.address, servicePort: expectedPort };
}

function helperEnvironment(): NodeJS.ProcessEnv {
  const environment = HostProcess.Environment.defaultValue();
  const env: NodeJS.ProcessEnv = {};
  for (const key of [
    "PATH",
    "HOME",
    "USERPROFILE",
    "SystemRoot",
    "SYSTEMROOT",
    "TEMP",
    "TMP",
    "TMPDIR",
    "SSL_CERT_FILE",
    "SSL_CERT_DIR",
    "HTTPS_PROXY",
    "HTTP_PROXY",
    "NO_PROXY",
  ]) {
    if (environment[key] !== undefined) env[key] = environment[key];
  }
  return env;
}

export async function startTailcatHelper(input: {
  readonly binaryPath: string;
  readonly targetPort: number;
  readonly stateDir: string;
  readonly signal?: AbortSignal;
}): Promise<TailcatHelper> {
  if (
    !Number.isInteger(input.targetPort) ||
    input.targetPort < 1 ||
    input.targetPort > 65_535 ||
    !NodePath.isAbsolute(input.stateDir)
  )
    throw new Error("Invalid Tailcat host configuration.");
  if (input.signal?.aborted) throw new Error("Tailcat startup was cancelled.");
  let child: NodeChildProcess.ChildProcessWithoutNullStreams;
  try {
    child = NodeChildProcess.spawn(input.binaryPath, [], {
      stdio: "pipe",
      windowsHide: true,
      env: helperEnvironment(),
    });
  } catch {
    throw new Error("Tailcat helper could not start.");
  }
  let resolveExit!: () => void;
  const exited = new Promise<void>((resolve) => {
    resolveExit = resolve;
  });
  let didExit = false;
  let closing: Promise<void> | undefined;
  const close = (): Promise<void> => {
    if (closing) return closing;
    closing = (async () => {
      if (didExit) return;
      if (child.stdin.writable) child.stdin.end('{"type":"close"}\n');
      const terminate = Effect.runFork(
        Effect.sleep("2 seconds").pipe(
          Effect.andThen(
            Effect.sync(() => {
              if (!didExit) child.kill();
            }),
          ),
        ),
      );
      const force = Effect.runFork(
        Effect.sleep("3 seconds").pipe(
          Effect.andThen(
            Effect.sync(() => {
              if (!didExit) child.kill("SIGKILL");
            }),
          ),
        ),
      );
      await exited;
      await Effect.runPromise(Effect.all([Fiber.interrupt(terminate), Fiber.interrupt(force)]));
    })();
    return closing;
  };
  const cancel = () => {
    void close();
  };
  input.signal?.addEventListener("abort", cancel, { once: true });
  let rejectReady!: (error: Error) => void;
  let resolveReady!: (ready: TailcatReady) => void;
  let settled = false;
  const readyPromise = new Promise<TailcatReady>((resolve, reject) => {
    resolveReady = resolve;
    rejectReady = reject;
  });
  const fail = (message: string) => {
    if (!settled) {
      settled = true;
      rejectReady(new Error(message));
    }
    void close();
  };
  child.on("error", () => fail("Tailcat helper could not start."));
  child.stdin.on("error", () => fail("Tailcat helper control channel closed."));
  child.stderr.resume();
  child.on("close", () => {
    didExit = true;
    input.signal?.removeEventListener("abort", cancel);
    if (!settled) {
      settled = true;
      rejectReady(new Error("Tailcat helper stopped before becoming ready."));
    }
    resolveExit();
  });
  let pending = "";
  child.stdout.setEncoding("utf8");
  child.stdout.on("data", (chunk: string) => {
    pending += chunk;
    if (Buffer.byteLength(pending) > MAX_LINE_BYTES) {
      pending = "";
      fail("Tailcat helper response exceeded its limit.");
      return;
    }
    let newline: number;
    while ((newline = pending.indexOf("\n")) !== -1) {
      const line = pending.slice(0, newline).trim();
      pending = pending.slice(newline + 1);
      if (!line || settled) continue;
      try {
        const ready = parseReadyLine(line, TAILCAT_SERVICE_PORT);
        if (ready) {
          settled = true;
          resolveReady(ready);
        }
      } catch {
        fail("Invalid Tailcat helper response.");
      }
    }
  });
  const timeout = Effect.runFork(
    Effect.sleep("45 seconds").pipe(
      Effect.andThen(
        Effect.sync(() => fail("Tailcat startup timed out. Check network connectivity.")),
      ),
    ),
  );
  child.stdin.write(
    JSON.stringify({
      type: "serve",
      target: `127.0.0.1:${input.targetPort}`,
      stateDir: input.stateDir,
      servicePort: TAILCAT_SERVICE_PORT,
    }) + "\n",
  );
  try {
    const ready = await readyPromise;
    return { ready, exited, close };
  } catch (error) {
    await close();
    throw error;
  } finally {
    await Effect.runPromise(Fiber.interrupt(timeout));
    input.signal?.removeEventListener("abort", cancel);
  }
}

export function buildTailcatPairingLink(
  input: TailcatReady & {
    readonly environmentId: string;
    readonly pairingCode: string;
  },
): string {
  const link = new URL("t3lite://tailcat");
  link.searchParams.set("v", "1");
  link.searchParams.set("address", input.address);
  link.searchParams.set("port", String(input.servicePort));
  link.searchParams.set("environmentId", input.environmentId);
  link.searchParams.set("pairingCode", input.pairingCode);
  return link.toString();
}
