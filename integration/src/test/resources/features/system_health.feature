Feature: System health and PostGIS readiness

  Scenario: Flyway baseline migration enables PostGIS on PostgreSQL
    Given the application has started against an empty PostgreSQL 18 database
    When the applied schema migrations and installed database extensions are inspected
    Then Flyway migration "V1__enable_postgis.sql" is recorded as applied
    And the "postgis" extension is installed and queryable

  Scenario: Public health check reports LarpSync as ok when the database is reachable
    Given database connectivity is healthy
    When a client requests the public system health endpoint
    Then the public health response has HTTP status 200 and JSON content type
    And the public health payload identifies service "LarpSync" with status "ok" and a valid UTC serverTime
    And the response includes a non-empty "X-Request-Id" correlation header

  Scenario: Public health check reports LarpSync as degraded without leaking database details
    Given database connectivity is failing
    When a client requests the public system health endpoint
    Then the public health response has HTTP status 503 and JSON content type
    And the public health payload identifies service "LarpSync" with status "degraded" and a valid UTC serverTime
    And the public health response body contains no internal database or stacktrace details

  Scenario: Operational probes are isolated on the internal management port
    Given the application has started against an empty PostgreSQL 18 database
    When an operator queries the liveness and readiness probes on the internal management port
    Then both probes return HTTP status 200 with overall status "UP"
    And the readiness probe reports "UP" for components "readinessState", "db", and "postgis"
    And requesting Actuator health on the public HTTP port returns HTTP status 404

  Scenario: PostgreSQL rejects plaintext TCP connections without mTLS
    Given the application has started against an empty PostgreSQL 18 database
    When a client attempts a plaintext JDBC connection without TLS
    Then PostgreSQL rejects the plaintext connection attempt with an SQL error
