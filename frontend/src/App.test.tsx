import "@testing-library/jest-dom/vitest";
import { cleanup, fireEvent, render, screen, waitFor } from "@solidjs/testing-library";
import { afterEach, describe, expect, it, vi } from "vitest";
import App from "./App";

function jsonResponse(body: unknown, status: number): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

describe("App", () => {
  afterEach(() => {
    cleanup();
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it("displays LarpSync, ok status, and UTC serverTime on HTTP 200", async () => {
    let resolveFetch: ((res: Response) => void) | undefined;
    const pendingFetch = vi.fn<typeof fetch>(
      () =>
        new Promise<Response>((resolve) => {
          resolveFetch = resolve;
        }),
    );
    vi.stubGlobal("fetch", pendingFetch);

    render(() => <App />);

    expect(screen.getByRole("heading", { name: "LarpSync" })).toBeInTheDocument();
    expect(screen.getByRole("status")).toHaveTextContent(/loading/i);

    resolveFetch?.(
      jsonResponse(
        {
          service: "LarpSync",
          status: "ok",
          serverTime: "2026-12-10T12:00:00Z",
        },
        200,
      ),
    );

    await waitFor(() => {
      expect(screen.getByTestId("health-status")).toHaveTextContent("ok");
    });
    expect(screen.getByTestId("server-time")).toHaveTextContent("2026-12-10T12:00:00Z");
  });

  it("displays degraded state and serverTime on HTTP 503", async () => {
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
    vi.stubGlobal("fetch", mockFetch);

    render(() => <App />);

    await waitFor(() => {
      expect(screen.getByTestId("health-status")).toHaveTextContent("degraded");
    });
    expect(screen.getByTestId("server-time")).toHaveTextContent("2026-12-10T12:00:00Z");
  });

  it("displays unreachable error state on network failure and recovers on Refresh click", async () => {
    const mockFetch = vi
      .fn<typeof fetch>()
      .mockRejectedValueOnce(new TypeError("Network down"))
      .mockResolvedValueOnce(
        jsonResponse(
          {
            service: "LarpSync",
            status: "ok",
            serverTime: "2026-12-10T12:05:00Z",
          },
          200,
        ),
      );
    vi.stubGlobal("fetch", mockFetch);

    render(() => <App />);

    await waitFor(() => {
      expect(screen.getByTestId("health-status")).toHaveTextContent("unreachable");
    });
    expect(screen.getByRole("alert")).toHaveTextContent(/unreachable/i);

    const refreshButton = screen.getByRole("button", { name: "Refresh" });
    fireEvent.click(refreshButton);

    await waitFor(() => {
      expect(screen.getByTestId("health-status")).toHaveTextContent("ok");
    });
    expect(screen.getByTestId("server-time")).toHaveTextContent("2026-12-10T12:05:00Z");
    expect(mockFetch).toHaveBeenCalledTimes(2);
  });

  it("displays unreachable state on HTTP 500 or malformed response", async () => {
    const mockFetch = vi
      .fn<typeof fetch>()
      .mockResolvedValueOnce(new Response("<html>500 Error</html>", { status: 500 }))
      .mockResolvedValueOnce(new Response("{bad json", { status: 200 }));
    vi.stubGlobal("fetch", mockFetch);

    render(() => <App />);

    await waitFor(() => {
      expect(screen.getByTestId("health-status")).toHaveTextContent("unreachable");
    });
    expect(screen.getByRole("alert")).toHaveTextContent(
      "Received an invalid or unexpected response from the backend.",
    );

    fireEvent.click(screen.getByRole("button", { name: "Refresh" }));

    await waitFor(() => {
      expect(mockFetch).toHaveBeenCalledTimes(2);
      expect(screen.getByTestId("health-status")).toHaveTextContent("unreachable");
    });
    expect(screen.getByRole("alert")).toHaveTextContent(
      "Received an invalid or unexpected response from the backend.",
    );
  });
});
