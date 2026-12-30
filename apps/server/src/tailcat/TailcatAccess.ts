import * as Context from "effect/Context";
import * as Console from "effect/Console";
import * as Duration from "effect/Duration";
import * as Effect from "effect/Effect";
import * as Layer from "effect/Layer";
import * as Path from "effect/Path";
import * as Schema from "effect/Schema";
import type * as Scope from "effect/Scope";
import * as EnvironmentAuth from "../auth/EnvironmentAuth.ts";
import * as ServerConfig from "../config.ts";
import * as ServerEnvironment from "../environment/ServerEnvironment.ts";
import { renderTerminalQrCode } from "../startupAccess.ts";
import { buildTailcatPairingLink, resolveTailcatBinary, startTailcatHelper } from "./helper.ts";

export class TailcatAccessError extends Schema.TaggedError<TailcatAccessError>()(
  "TailcatAccessError",
  {
    message: Schema.String,
  },
) {}

export class TailcatAccess extends Context.Service<
  TailcatAccess,
  {
    readonly run: (localPort: number) => Effect.Effect<void, TailcatAccessError, Scope.Scope>;
  }
>()("t3/tailcat/TailcatAccess") {}

export const layer = Layer.effect(
  TailcatAccess,
  Effect.gen(function* () {
    const config = yield* ServerConfig.ServerConfig;
    const path = yield* Path.Path;
    const auth = yield* EnvironmentAuth.EnvironmentAuth;
    const environment = yield* ServerEnvironment.ServerEnvironment;
    const run = Effect.fn("TailcatAccess.run")(function* (localPort: number) {
      const binaryPath = yield* Effect.try({
        try: resolveTailcatBinary,
        catch: () =>
          new TailcatAccessError({
            message:
              "Tailcat helper is missing. Build or install the Tailcat-enabled distribution, or set T3CODE_TAILCAT_BIN to its absolute path.",
          }),
      });
      const helper = yield* Effect.acquireRelease(
        Effect.tryPromise({
          try: (signal) =>
            startTailcatHelper({
              binaryPath,
              targetPort: localPort,
              stateDir: path.join(config.baseDir, "tailcat"),
              signal,
            }),
          catch: () =>
            new TailcatAccessError({
              message:
                "Tailcat could not start. Check the installed helper and network connectivity.",
            }),
        }),
        (helper) => Effect.promise(() => helper.close()),
      );
      const environmentId = yield* environment.getEnvironmentId;
      const issued = yield* auth
        .createPairingLink({ ttl: Duration.minutes(15), label: "Tailcat App" })
        .pipe(
          Effect.mapError(
            () =>
              new TailcatAccessError({
                message: "Tailcat is connected, but a device pairing link could not be issued.",
              }),
          ),
        );
      const link = buildTailcatPairingLink({
        ...helper.ready,
        environmentId,
        pairingCode: issued.credential,
      });
      // Pairing capabilities go to the local terminal, never the structured application logger.
      yield* Console.log(
        "Tailcat is ready. Scan in the App; this pairing link expires in 15 minutes.",
        renderTerminalQrCode(link),
        link,
      );
      yield* Effect.promise(() => helper.exited);
      return yield* new TailcatAccessError({
        message: "Tailcat stopped. Restart the host to restore remote access.",
      });
    });
    return TailcatAccess.of({ run });
  }),
);
