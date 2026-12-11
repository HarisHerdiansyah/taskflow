import { createClient, createConfig } from "./generated/client";
import { client as defaultClient } from "./generated/client.gen";
import type {
  ApiResponseLoginResponse,
  ClientOptions,
} from "./generated/types.gen";

const baseUrl = process.env.NEXT_PUBLIC_API_URL ?? "http://localhost:8080";

defaultClient.setConfig({ baseUrl, credentials: "include" });

export const apiClient = createClient(
  createConfig<ClientOptions>({
    baseUrl,
    headers: {
      "Content-Type": "application/json",
    },
    credentials: "include",
  }),
);

const clonedRequests = new WeakMap<Request, Request>();
let accessToken = "";
let refreshPromise: Promise<string | null> | null = null;

export function getAccessToken(): string {
  return accessToken;
}

export function clearAccessToken(): void {
  accessToken = "";
}

export async function refreshAccessToken(): Promise<string | null> {
  if (!refreshPromise) {
    refreshPromise = (async () => {
      try {
        const res = await globalThis.fetch(`${baseUrl}/api/auth/refresh`, {
          method: "POST",
          credentials: "include",
        });

        if (!res.ok) {
          accessToken = "";
          return null;
        }

        const body = (await res.json()) as ApiResponseLoginResponse;
        accessToken = body.data?.accessToken ?? "";
        return accessToken || null;
      } catch {
        accessToken = "";
        return null;
      }
    })().finally(() => {
      refreshPromise = null;
    });
  }

  return refreshPromise;
}

export async function ensureSession(): Promise<boolean> {
  if (accessToken) {
    return true;
  }
  const token = await refreshAccessToken();
  return token !== null;
}

apiClient.interceptors.request.use((req) => {
  if (accessToken) {
    req.headers.set("Authorization", `Bearer ${accessToken}`);
  }
  clonedRequests.set(req, req.clone());
  return req;
});

apiClient.interceptors.response.use(async (res, req) => {
  const url = res.url || req.url;
  const isLoginEndpoint = url.includes("/api/auth/login");
  const isRefreshEndpoint = url.includes("/api/auth/refresh");
  const isLogoutEndpoint = url.includes("/api/auth/logout");

  if (res.ok && isLoginEndpoint) {
    const body = (await res.clone().json()) as ApiResponseLoginResponse;
    accessToken = body.data?.accessToken ?? "";
    return res;
  }

  if (res.ok && isLogoutEndpoint) {
    clearAccessToken();
    return res;
  }

  if (res.status === 401 && !isLoginEndpoint && !isRefreshEndpoint) {
    const newAt = await refreshAccessToken();

    if (newAt) {
      const baseRequest = clonedRequests.get(req) ?? req;
      const retryHeaders = new Headers(baseRequest.headers);
      retryHeaders.set("Authorization", `Bearer ${newAt}`);

      return globalThis.fetch(
        new Request(baseRequest, {
          headers: retryHeaders,
          credentials: "include",
        }),
      );
    }

    if (
      typeof window !== "undefined" &&
      !window.location.pathname.startsWith("/auth")
    ) {
      window.location.href = "/auth";
    }
  }

  return res;
});
