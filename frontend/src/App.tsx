import { Match, Show, Switch, createResource } from "solid-js";
import { fetchHealth, type HealthCheckResult } from "./api/healthClient";

export interface AppProps {
  loadHealth?: () => Promise<HealthCheckResult>;
}

function asOk(result: HealthCheckResult | undefined) {
  return result?.kind === "ok" ? result : undefined;
}

function asDegraded(result: HealthCheckResult | undefined) {
  return result?.kind === "degraded" ? result : undefined;
}

function asError(result: HealthCheckResult | undefined) {
  return result?.kind === "error" ? result : undefined;
}

export default function App(props: AppProps) {
  const [health, { refetch }] = createResource(() =>
    (props.loadHealth ?? fetchHealth)(),
  );

  return (
    <main>
      <h1>LarpSync</h1>

      <Show when={health.loading}>
        <p role="status">Loading health status...</p>
      </Show>

      <Show when={!health.loading ? health() : undefined}>
        {(result) => (
          <Switch>
            <Match when={asOk(result())}>
              {(okResult) => (
                <section aria-label="Service health">
                  <p>
                    Service: <strong>{okResult().payload.service}</strong>
                  </p>
                  <p>
                    Status: <span data-testid="health-status">ok</span>
                  </p>
                  <p>
                    Server Time (UTC):{" "}
                    <time
                      dateTime={okResult().payload.serverTime}
                      data-testid="server-time"
                    >
                      {okResult().payload.serverTime}
                    </time>
                  </p>
                </section>
              )}
            </Match>

            <Match when={asDegraded(result())}>
              {(degradedResult) => (
                <section aria-label="Service health" role="alert">
                  <p>
                    Service: <strong>{degradedResult().payload.service}</strong>
                  </p>
                  <p>
                    Status: <span data-testid="health-status">degraded</span>
                  </p>
                  <p>
                    Server Time (UTC):{" "}
                    <time
                      dateTime={degradedResult().payload.serverTime}
                      data-testid="server-time"
                    >
                      {degradedResult().payload.serverTime}
                    </time>
                  </p>
                </section>
              )}
            </Match>

            <Match when={asError(result())}>
              {(errorResult) => (
                <section aria-label="Service health" role="alert">
                  <p>
                    Status: <span data-testid="health-status">unreachable</span>
                  </p>
                  <p>{errorResult().message}</p>
                </section>
              )}
            </Match>
          </Switch>
        )}
      </Show>

      <div>
        <button type="button" onClick={() => void refetch()} disabled={health.loading}>
          Refresh
        </button>
      </div>
    </main>
  );
}
