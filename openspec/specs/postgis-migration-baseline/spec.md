# postgis-migration-baseline Specification

## Purpose

Manage PostgreSQL 18 schema initialization in `:persistence` via Flyway starting with PostGIS extension enablement, and expose JDBC database connectivity and PostGIS readiness adapters behind pure-Java **Domain Port** contracts declared in `:domain`.

## Requirements

### Requirement: Flyway baseline migration enables PostGIS with strict startup validation
The `:persistence` module SHALL provide a versioned Flyway SQL migration `persistence/src/main/resources/db/migration/V1__enable_postgis.sql` containing `CREATE EXTENSION IF NOT EXISTS postgis;` and run migrations with validation enabled when the application boots against PostgreSQL 18.

#### Scenario: Starting against an empty PostgreSQL 18 database enables PostGIS
- **GIVEN** an empty PostgreSQL 18 container with PostGIS packages installed
- **WHEN** the backend starts and runs Flyway migrations
- **THEN** migration `V1__enable_postgis.sql` is recorded in `flyway_schema_history`
- **AND** the `postgis` extension is installed and queryable in PostgreSQL

### Requirement: Domain ports decouple database health and PostGIS readiness from JDBC
The `:domain` module SHALL declare pure-Java `DatabaseHealthCheck` and `PostGisReadinessCheck` **Domain Port** interfaces under `org.larpconnect.merkhet.domain.health` with no Spring JDBC or SQL driver imports.

#### Scenario: Persistence configuration registers JDBC adapters without cross-module imports
- **GIVEN** the `PersistenceConfiguration` **Module Configuration** in `:persistence`
- **WHEN** the Spring context provides a `JdbcClient` bean
- **THEN** `PersistenceConfiguration` exports `DatabaseHealthCheck` and `PostGisReadinessCheck` adapter beans without importing sibling module configurations

### Requirement: Database health adapter verifies connectivity with SELECT 1
The JDBC `DatabaseHealthCheck` adapter SHALL execute `SELECT 1` against the configured PostgreSQL datasource, returning `true` when the query yields `1` and returning `false` while logging a credential-free warning when a Spring `DataAccessException` occurs.

#### Scenario: Reachable database reports healthy
- **GIVEN** a datasource where `SELECT 1` succeeds and returns `1`
- **WHEN** `DatabaseHealthCheck.isHealthy()` is called
- **THEN** the adapter returns `true`

#### Scenario: Failing database query reports unhealthy without throwing
- **GIVEN** a datasource query that raises a `DataAccessException`
- **WHEN** `DatabaseHealthCheck.isHealthy()` is called
- **THEN** the adapter returns `false`
- **AND** it does not propagate the exception to callers

### Requirement: PostGIS readiness adapter confirms the extension is installed
The JDBC `PostGisReadinessCheck` adapter SHALL query `pg_extension` for `extname = 'postgis'`, returning `true` when present and `false` without throwing when absent or when data access fails.

#### Scenario: Installed PostGIS extension reports ready
- **GIVEN** a PostgreSQL database where `postgis` appears in `pg_extension`
- **WHEN** `PostGisReadinessCheck.isPostGisInstalled()` is called
- **THEN** the adapter returns `true`

#### Scenario: Missing extension or query error reports not ready
- **GIVEN** a query returning no row for `postgis` or raising a `DataAccessException`
- **WHEN** `PostGisReadinessCheck.isPostGisInstalled()` is called
- **THEN** the adapter returns `false`
