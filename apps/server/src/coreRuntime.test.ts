import { assert, it } from "@effect/vitest";
import { CoreEnvironmentHttpApi, DEFAULT_RUNTIME_MODE } from "@t3tools/contracts";
import * as Effect from "effect/Effect";
import * as Layer from "effect/Layer";

import * as DeviceService from "./device/DeviceService.ts";
import * as PullRequestService from "./pullRequest/PullRequestService.ts";
import * as IssueService from "./issue/IssueService.ts";
import * as IssueTrackerConnections from "./issue/IssueTrackerConnections.ts";
import * as ScheduledTaskService from "./scheduledTasks/ScheduledTaskService.ts";
import * as WorkflowRuntime from "./workflows/WorkflowRuntime.ts";
import * as SpeechService from "./speech/SpeechService.ts";
import * as PortScanner from "./preview/PortScanner.ts";

const peripheralLayers = Layer.mergeAll(
  DeviceService.layerUnavailable,
  PullRequestService.layerUnavailable,
  IssueService.layerUnavailable,
  IssueTrackerConnections.layerUnavailable,
  ScheduledTaskService.layerUnavailable,
  WorkflowRuntime.layerUnavailable,
  SpeechService.layerUnavailable,
  PortScanner.layer,
);

it("retains pairing and renewal endpoints while leaving removed HTTP groups unmounted", () => {
  const api = CoreEnvironmentHttpApi;
  assert.equal(api.groups.auth.endpoints.token.path, "/oauth/token");
  assert.equal(api.groups.auth.endpoints.webSocketTicket.path, "/api/auth/websocket-ticket");
  assert.equal(api.groups.auth.endpoints.revokeClient.path, "/api/auth/clients/revoke");
  assert.deepEqual(
    Object.keys(api.groups).sort(),
    ["auth", "metadata", "orchestration", "peerLink", "projects"].sort(),
  );
  assert.equal(DEFAULT_RUNTIME_MODE, "full-access");
});

it.effect(
  "constructs removed capabilities without a database, host config, SDK or process services",
  () =>
    Effect.gen(function* () {
      const devices = yield* DeviceService.DeviceService;
      const tasks = yield* ScheduledTaskService.ScheduledTaskService;
      const speech = yield* SpeechService.SpeechService;
      const scanner = yield* PortScanner.PortDiscovery;
      const trackers = yield* IssueTrackerConnections.IssueTrackerConnections;
      const definitions = yield* WorkflowRuntime.WorkflowDefinitions;
      assert.equal((yield* devices.state).hostStatus, "disabled");
      assert.equal((yield* devices.state).agentAccessEnabled, false);
      for (const result of yield* Effect.all([
        Effect.exit(devices.list),
        Effect.exit(tasks.list()),
        Effect.exit(speech.status),
        Effect.exit(trackers.list),
      ]))
        assert.equal(result._tag, "Failure");
      assert.deepEqual(yield* scanner.scan(), []);
      assert.deepEqual(yield* definitions.read.pipe(Effect.map((value) => value.files)), []);
      assert.equal(
        (yield* definitions.save("must-not-write.ts", "throw new Error('must not run')")).changed,
        false,
      );
    }).pipe(Effect.provide(peripheralLayers)),
);
