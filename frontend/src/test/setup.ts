import "@testing-library/jest-dom/vitest";

const NativeRequest = globalThis.Request;

class BrowserCompatibleRequest extends NativeRequest {
  constructor(input: RequestInfo | URL, init?: RequestInit) {
    const resolvedInput =
      typeof input === "string" && input.startsWith("/")
        ? new URL(input, window.location.href).toString()
        : input;
    super(resolvedInput, init);
  }
}

globalThis.Request = BrowserCompatibleRequest;
