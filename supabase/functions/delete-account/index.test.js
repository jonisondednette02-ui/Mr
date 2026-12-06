import { strict as assert } from "node:assert";
import { test } from "node:test";
import { createDeleteAccountHandler } from "./index.ts";

function createHarness({ lastSignInAt = new Date().toISOString(), prepareStatus = 200 } = {}) {
  const calls = [];
  const env = {
    SUPABASE_URL: "https://wallet.supabase.co",
    SUPABASE_ANON_KEY: "anon-test",
    SUPABASE_SERVICE_ROLE_KEY: "service-test",
  };
  const fetchImpl = async (input, init = {}) => {
    const url = String(input);
    calls.push({ url, init });
    if (url.endsWith("/auth/v1/user")) {
      return Response.json({ id: "user-1" });
    }
    if (url.endsWith("/auth/v1/admin/users/user-1") && init.method !== "DELETE") {
      return Response.json({ user: { last_sign_in_at: lastSignInAt } });
    }
    if (url.endsWith("/rest/v1/rpc/prepare_wallet_account_deletion")) {
      if (prepareStatus !== 200) {
        return Response.json(
          { message: "Resolve pending payments, withdrawals, and crypto sends before deleting your account" },
          { status: prepareStatus },
        );
      }
      return Response.json({ ok: true, deletion_prepared: true });
    }
    if (url.endsWith("/auth/v1/admin/users/user-1") && init.method === "DELETE") {
      return Response.json({ id: "user-1" });
    }
    throw new Error(`Unexpected request: ${url}`);
  };
  return {
    calls,
    handler: createDeleteAccountHandler({ env: (name) => env[name] || "", fetchImpl }),
  };
}

test("account deletion requires a bearer token before contacting Supabase", async () => {
  const { calls, handler } = createHarness();
  const response = await handler(new Request("https://edge.test", { method: "POST" }));
  assert.equal(response.status, 401);
  assert.equal(calls.length, 0);
});

test("account deletion requires a recent sign-in", async () => {
  const { calls, handler } = createHarness({
    lastSignInAt: new Date(Date.now() - 10 * 60 * 1000).toISOString(),
  });
  const response = await handler(
    new Request("https://edge.test", {
      method: "POST",
      headers: { Authorization: "Bearer user-access-token" },
    }),
  );
  assert.equal(response.status, 403);
  assert.equal(calls.some((call) => call.url.includes("/rpc/prepare_wallet_account_deletion")), false);
  assert.equal(calls.some((call) => call.init.method === "DELETE"), false);
});

test("successful deletion prepares the owned profile before deleting its Auth user", async () => {
  const { calls, handler } = createHarness();
  const response = await handler(
    new Request("https://edge.test", {
      method: "POST",
      headers: { Authorization: "Bearer user-access-token" },
    }),
  );
  assert.equal(response.status, 200);
  assert.deepEqual(await response.json(), { ok: true, deleted: true });
  const prepareIndex = calls.findIndex((call) => call.url.includes("/rpc/prepare_wallet_account_deletion"));
  const deleteIndex = calls.findIndex((call) => call.init.method === "DELETE");
  assert.ok(prepareIndex >= 0);
  assert.ok(deleteIndex > prepareIndex);
  assert.equal(calls[prepareIndex].init.headers.Authorization, "Bearer user-access-token");
  assert.equal(calls[deleteIndex].init.headers.Authorization, "Bearer service-test");
});

test("pending financial operations block account deletion", async () => {
  const { calls, handler } = createHarness({ prepareStatus: 400 });
  const response = await handler(
    new Request("https://edge.test", {
      method: "POST",
      headers: { Authorization: "Bearer user-access-token" },
    }),
  );
  assert.equal(response.status, 400);
  assert.match((await response.json()).error, /pending payments/);
  assert.equal(calls.some((call) => call.init.method === "DELETE"), false);
});
