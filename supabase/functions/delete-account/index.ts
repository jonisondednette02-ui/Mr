const CORS_HEADERS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type, Authorization",
  "Cache-Control": "no-store",
};

function jsonResponse(status: number, payload: Record<string, unknown>): Response {
  return new Response(JSON.stringify(payload), {
    status,
    headers: { ...CORS_HEADERS, "Content-Type": "application/json; charset=utf-8" },
  });
}

function envValue(name: string): string {
  return typeof Deno !== "undefined" ? Deno.env.get(name) || "" : "";
}

function requiredEnv(name: string, getEnv: (name: string) => string): string {
  const value = getEnv(name).trim();
  if (!value) {
    throw Object.assign(new Error(`Missing server configuration: ${name}.`), {
      statusCode: 503,
    });
  }
  return value;
}

function errorResponse(error: unknown): Response {
  const err = error as Error & { statusCode?: number };
  const status = Number.isInteger(err?.statusCode) ? err.statusCode! : 500;
  return jsonResponse(status, {
    error: status >= 500 ? "Account deletion could not be completed." : err.message,
  });
}

export function createDeleteAccountHandler(options: {
  env?: (name: string) => string;
  fetchImpl?: typeof fetch;
} = {}) {
  const getEnv = options.env || envValue;
  const fetchImpl = options.fetchImpl || fetch;

  async function fetchJson(url: string, init: RequestInit, statusCode: number): Promise<Record<string, any>> {
    const response = await fetchImpl(url, init);
    const text = await response.text();
    if (!response.ok) {
      let message = "Account deletion service request failed.";
      if (statusCode < 500 && text) {
        try {
          const payload = JSON.parse(text);
          const databaseMessage = String(payload.message || payload.msg || "");
          const safeMessages = new Set([
            "Authentication required",
            "Sign in again before deleting your account",
            "Resolve pending payments, withdrawals, and crypto sends before deleting your account",
            "Wallet profile not found",
          ]);
          message = safeMessages.has(databaseMessage)
            ? databaseMessage
            : "Account deletion request was rejected.";
        } catch {
          message = "Account deletion request was rejected.";
        }
      }
      throw Object.assign(new Error(message), { statusCode });
    }
    if (!text) return {};
    try {
      return JSON.parse(text);
    } catch {
      throw Object.assign(new Error("Account deletion service returned invalid JSON."), {
        statusCode: 502,
      });
    }
  }

  return async function handle(request: Request): Promise<Response> {
    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: CORS_HEADERS });
    }
    if (request.method !== "POST") {
      return jsonResponse(405, { error: "Method not allowed." });
    }

    try {
      const supabaseUrl = requiredEnv("SUPABASE_URL", getEnv).replace(/\/+$/, "");
      const anonKey = requiredEnv("SUPABASE_ANON_KEY", getEnv);
      const serviceKey = requiredEnv("SUPABASE_SERVICE_ROLE_KEY", getEnv);
      const authorization = request.headers.get("authorization") || "";
      const tokenMatch = /^Bearer\s+(.+)$/i.exec(authorization);
      const accessToken = tokenMatch?.[1]?.trim() || "";
      if (!accessToken) {
        throw Object.assign(new Error("Authentication required."), { statusCode: 401 });
      }

      const user = await fetchJson(
        `${supabaseUrl}/auth/v1/user`,
        { headers: { apikey: anonKey, Authorization: `Bearer ${accessToken}` } },
        401,
      );
      const userId = String(user.id || "");
      if (!userId) {
        throw Object.assign(new Error("Authenticated user not found."), { statusCode: 401 });
      }

      const adminUserResponse = await fetchJson(
        `${supabaseUrl}/auth/v1/admin/users/${encodeURIComponent(userId)}`,
        { headers: { apikey: serviceKey, Authorization: `Bearer ${serviceKey}` } },
        502,
      );
      const adminUser = adminUserResponse.user || adminUserResponse;
      const lastSignInAt = Date.parse(String(adminUser.last_sign_in_at || ""));
      if (
        !Number.isFinite(lastSignInAt) ||
        lastSignInAt > Date.now() + 60 * 1000 ||
        Date.now() - lastSignInAt > 5 * 60 * 1000
      ) {
        throw Object.assign(new Error("Sign in again before deleting your account."), {
          statusCode: 403,
        });
      }

      await fetchJson(
        `${supabaseUrl}/rest/v1/rpc/prepare_wallet_account_deletion`,
        {
          method: "POST",
          headers: {
            apikey: anonKey,
            Authorization: `Bearer ${accessToken}`,
            "Content-Type": "application/json",
          },
          body: "{}",
        },
        400,
      );

      await fetchJson(
        `${supabaseUrl}/auth/v1/admin/users/${encodeURIComponent(userId)}`,
        {
          method: "DELETE",
          headers: { apikey: serviceKey, Authorization: `Bearer ${serviceKey}` },
        },
        502,
      );
      return jsonResponse(200, { ok: true, deleted: true });
    } catch (error) {
      return errorResponse(error);
    }
  };
}

if (import.meta.main) {
  Deno.serve(createDeleteAccountHandler());
}
