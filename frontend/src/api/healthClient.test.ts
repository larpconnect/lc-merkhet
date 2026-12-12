import { afterEach, describe, expect, it, vi } from "vitest";
import { createHealthClient, fetchHealth } from "./healthClient";

function jsonResponse(body: unknown, status: number): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

function textResponse(body: string, status: number, contentType = "text/html"): Response {
  return new Response(body, {
    status,
    headers: { "Content-Type": contentType },
  });
}

describe("healthClient", () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it("returns ok result on HTTP 200 valid payload", async () => {
    const mockFetch = vi.fn<typeof fetch>().mockResolvedValue(
      jsonResponse(
        {
          service: "LarpSync",
          status: "ok",
          serverTime: "2026-12-10T12:00:00Z",
        },
        200,
      ),
    );
    vi.stubGlobal("fetch", mockFetch);

    const result = await fetchHealth();

    expect(mockFetch).toHaveBeenCalledTimes(1);
    const requestArg = mockFetch.mock.calls[0]?.[0];
    expect(requestArg).toBeInstanceOf(Request);
    expect((requestArg as Request).url).toContain("/api/v1/health");
    expect(result).toEqual({
      kind: "ok",
      payload: {
        service: "LarpSync",
        status: "ok",
        serverTime: "2026-12-10T12:00:00Z",
      },
    });
  });

  it("returns degraded result on HTTP 503 valid payload", async () => {
    const mockFetch = vi.fn<typeof fetch>().mockResolvedValue(
      jsonResponse(
        {
          service: "LarpSync",
          status: "degraded",
          serverTime: "2026-12-10T12:00:00Z",
        },
        503,
      ),
    );

    const client = createHealthClient(mockFetch);
    const result = await client.getHealth();

    expect(result).toEqual({
      kind: "degraded",
      payload: {
        service: "LarpSync",
        status: "degraded",
        serverTime: "2026-12-10T12:00:00Z",
      },
    });
  });

  it("returns unreachable error result when fetch rejects with a network failure", async () => {
    const mockFetch = vi
      .fn<typeof fetch>()
      .mockRejectedValue(new TypeError("Failed to fetch"));

    const client = createHealthClient(mockFetch);
    const result = await client.getHealth();

    expect(result).toEqual({
      kind: "error",
      message: "Backend service is currently unreachable.",
    });
  });

  it("returns invalid response error on HTTP 200 with non-JSON or malformed JSON body", async () => {
    const invalidJsonFetch = vi
      .fn<typeof fetch>()
      .mockResolvedValueOnce(textResponse("<html>502</html>", 200))
      .mockResolvedValueOnce(textResponse("{bad", 200, "application/json"));

    const client = createHealthClient(invalidJsonFetch);

    expect(await client.getHealth()).toEqual({
      kind: "error",
      message: "Received an invalid or unexpected response from the backend.",
    });
    expect(await client.getHealth()).toEqual({
      kind: "error",
      message: "Received an invalid or unexpected response from the backend.",
    });
  });

  it("returns invalid response error on HTTP 503 with non-JSON HTML body", async () => {
    const htmlErrorFetch = vi
      .fn<typeof fetch>()
      .mockResolvedValue(textResponse("<html><body>503 Service Unavailable</body></html>", 503));

    const client = createHealthClient(htmlErrorFetch);

    expect(await client.getHealth()).toEqual({
      kind: "error",
      message: "Received an invalid or unexpected response from the backend.",
    });
  });

  it("rejects payloads with unexpected extra properties (additionalProperties: false)", async () => {
    const extraPropFetch = vi
      .fn<typeof fetch>()
      .mockResolvedValueOnce(
        jsonResponse(
          {
            service: "LarpSync",
            status: "ok",
            serverTime: "2026-12-10T12:00:00Z",
            extra: "forbidden",
          },
          200,
        ),
      )
      .mockResolvedValueOnce(
        jsonResponse(
          {
            service: "LarpSync",
            status: "degraded",
            serverTime: "2026-12-10T12:00:00Z",
            detail: "db down",
          },
          503,
        ),
      );

    const client = createHealthClient(extraPropFetch);

    expect(await client.getHealth()).toEqual({
      kind: "error",
      message: "Received an invalid or unexpected response from the backend.",
    });
    expect(await client.getHealth()).toEqual({
      kind: "error",
      message: "Received an invalid or unexpected response from the backend.",
    });
  });

  it("rejects non-ISO-8601 serverTime values and mismatched status codes", async () => {
    const badTimestampFetch = vi
      .fn<typeof fetch>()
      .mockResolvedValueOnce(
        jsonResponse(
          {
            service: "LarpSync",
            status: "ok",
            serverTime: "2026-12-10",
          },
          200,
        ),
      )
      .mockResolvedValueOnce(
        jsonResponse(
          {
            service: "LarpSync",
            status: "ok",
            serverTime: "12345",
          },
          200,
        ),
      )
      .mockResolvedValueOnce(
        jsonResponse(
          {
            service: "LarpSync",
            status: "ok",
            serverTime: "not-a-timestamp",
          },
          200,
        ),
      )
      .mockResolvedValueOnce(
        jsonResponse(
          {
            service: "LarpSync",
            status: "degraded",
            serverTime: "2026-12-10T12:00:00Z",
          },
          200,
        ),
      )
      .mockResolvedValueOnce(
        jsonResponse(
          {
            service: "LarpSync",
            status: "degraded",
            serverTime: "2026-12-10T12:00:00Z",
          },
          500,
        ),
      );

    const client = createHealthClient(badTimestampFetch);

    for (let i = 0; i < 5; i += 1) {
      expect(await client.getHealth()).toEqual({
        kind: "error",
        message: "Received an invalid or unexpected response from the backend.",
      });
    }
  });
});
