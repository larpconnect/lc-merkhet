import createClient from "openapi-fetch";
import type { components, paths } from "../generated/api";

export type HealthResponse = components["schemas"]["HealthResponse"];

export type HealthCheckResult =
  | { kind: "ok"; payload: HealthResponse }
  | { kind: "degraded"; payload: HealthResponse }
  | { kind: "error"; message: string };

const INVALID_RESPONSE_MESSAGE =
  "Received an invalid or unexpected response from the backend.";
const UNREACHABLE_MESSAGE = "Backend service is currently unreachable.";

const ISO_DATE_TIME_PATTERN =
  /^(\d{4})-(\d{2})-(\d{2})[Tt](\d{2}):(\d{2}):(\d{2})(?:\.\d{1,9})?(?:[Zz]|([+-])(\d{2}):(\d{2}))$/;

function isIsoDateTime(value: unknown): value is string {
  if (typeof value !== "string") {
    return false;
  }
  const match = ISO_DATE_TIME_PATTERN.exec(value);
  if (!match) {
    return false;
  }
  const month = Number(match[2]);
  const day = Number(match[3]);
  const hour = Number(match[4]);
  const minute = Number(match[5]);
  const second = Number(match[6]);
  if (
    month < 1 ||
    month > 12 ||
    day < 1 ||
    day > 31 ||
    hour > 23 ||
    minute > 59 ||
    second > 60
  ) {
    return false;
  }
  if (match[8] !== undefined && match[9] !== undefined) {
    const offsetHour = Number(match[8]);
    const offsetMinute = Number(match[9]);
    if (offsetHour > 23 || offsetMinute > 59) {
      return false;
    }
  }
  return !Number.isNaN(Date.parse(value));
}

function isHealthResponse(value: unknown): value is HealthResponse {
  if (typeof value !== "object" || value === null || Array.isArray(value)) {
    return false;
  }
  const candidate = value as Record<string, unknown>;
  const keys = Object.keys(candidate);
  if (
    keys.length !== 3 ||
    !Object.hasOwn(candidate, "service") ||
    !Object.hasOwn(candidate, "status") ||
    !Object.hasOwn(candidate, "serverTime")
  ) {
    return false;
  }
  return (
    candidate.service === "LarpSync" &&
    (candidate.status === "ok" || candidate.status === "degraded") &&
    isIsoDateTime(candidate.serverTime)
  );
}

export function createHealthClient(customFetch?: typeof fetch) {
  return {
    async getHealth(): Promise<HealthCheckResult> {
      const baseFetch: typeof fetch =
        customFetch ??
        ((input: RequestInfo | URL, init?: RequestInit) => globalThis.fetch(input, init));
      let receivedHttpResponse = false;
      const trackedFetch: typeof fetch = async (input, init) => {
        const res = await baseFetch(input, init);
        receivedHttpResponse = true;
        return res;
      };
      const client = createClient<paths>({ baseUrl: "", fetch: trackedFetch });

      try {
        const { data, error, response } = await client.GET("/api/v1/health");

        if (response.status === 200 && isHealthResponse(data) && data.status === "ok") {
          return { kind: "ok", payload: data };
        }

        if (
          response.status === 503 &&
          isHealthResponse(error) &&
          error.status === "degraded"
        ) {
          return { kind: "degraded", payload: error };
        }

        return {
          kind: "error",
          message: INVALID_RESPONSE_MESSAGE,
        };
      } catch {
        return {
          kind: "error",
          message: receivedHttpResponse ? INVALID_RESPONSE_MESSAGE : UNREACHABLE_MESSAGE,
        };
      }
    },
  };
}

export async function fetchHealth(): Promise<HealthCheckResult> {
  return createHealthClient().getHealth();
}
