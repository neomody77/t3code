import { assert, it } from "@effect/vitest";
import * as ConfigProvider from "effect/ConfigProvider";
import * as Effect from "effect/Effect";
import * as Layer from "effect/Layer";
import * as TestClock from "effect/testing/TestClock";
import { FetchHttpClient } from "effect/http";
import { vi } from "vite-plus/test";

import * as AnalyticsService from "./AnalyticsService.ts";
import { getServerOwners } from "./Identify.ts";

it.effect(
  "never collects or exports client activity, even when legacy configuration enables it",
  () => {
    const fetch = vi.fn<typeof globalThis.fetch>(async () => new Response(null, { status: 202 }));
    return Effect.gen(function* () {
      const analytics = yield* AnalyticsService.AnalyticsService;
      assert.deepEqual(yield* getServerOwners, []);
      assert.isFalse(yield* analytics.record("client.turn.requested", { model: "test-model" }));
      yield* analytics.recordOwners([], "client");
      assert.isFalse(yield* analytics.record("agent.feedback", { userRequested: false }));
      yield* TestClock.adjust("1 hour");
      yield* analytics.flush;
      assert.equal(fetch.mock.calls.length, 0);
    }).pipe(
      Effect.provide(
        Layer.mergeAll(
          AnalyticsService.layer,
          FetchHttpClient.layer.pipe(Layer.provide(Layer.succeed(FetchHttpClient.Fetch, fetch))),
          ConfigProvider.layer(
            ConfigProvider.fromEnv({
              env: {
                T3CODE_TELEMETRY_ENABLED: "true",
                T3CODE_POSTHOG_HOST: "https://ingest.example.test",
                T3CODE_POSTHOG_KEY: "test-key",
              },
            }),
          ),
        ),
      ),
    );
  },
);
