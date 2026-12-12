package org.larpconnect.merkhet.integration.steps;

import static org.assertj.core.api.Assertions.assertThat;

import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Cucumber step definitions verifying Flyway PostGIS migration, health API, and Actuator probes.
 */
public final class SystemHealthSteps {

  private static final JsonMapper JSON_MAPPER = JsonMapper.builder().build();
  private static final TypeReference<Map<String, Object>> MAP_TYPE = mapTypeReference();

  private final int serverPort;
  private final int managementPort;
  private final JdbcClient jdbcClient;

  private @Nullable List<String> appliedMigrations;
  private @Nullable List<String> installedExtensions;
  private @Nullable String postGisVersion;
  private @Nullable HttpResponse<String> lastPublicResponse;
  private @Nullable HttpResponse<String> lastLivenessResponse;
  private @Nullable HttpResponse<String> lastReadinessResponse;
  private @Nullable SQLException lastPlaintextConnectionError;

  /**
   * Constructs step definitions with injected Spring server ports and JDBC client.
   *
   * @param serverPort randomized public HTTP port
   * @param managementPort randomized internal management port
   * @param jdbcClient Spring JDBC client bound to Testcontainers PostgreSQL
   */
  public SystemHealthSteps(
      @Value("${local.server.port}") int serverPort,
      @Value("${local.management.port}") int managementPort,
      JdbcClient jdbcClient) {
    this.serverPort = serverPort;
    this.managementPort = managementPort;
    this.jdbcClient = jdbcClient;
  }

  @After
  public void resetDatabaseHealthToggle() {
    ToggleableHealthTestConfiguration.setHealthy(true);
  }

  @Given("the application has started against an empty PostgreSQL 18 database")
  public void applicationStartedAgainstEmptyPostgresDatabase() {
    assertThat(serverPort).isPositive();
    assertThat(managementPort).isPositive();
  }

  @Given("database connectivity is healthy")
  public void databaseConnectivityIsHealthy() {
    ToggleableHealthTestConfiguration.setHealthy(true);
  }

  @Given("database connectivity is failing")
  public void databaseConnectivityIsFailing() {
    ToggleableHealthTestConfiguration.setHealthy(false);
  }

  @When("the applied schema migrations and installed database extensions are inspected")
  public void appliedMigrationsAndExtensionsAreInspected() {
    appliedMigrations =
        queryNonNullStrings("SELECT script FROM flyway_schema_history WHERE success = true");
    installedExtensions = queryNonNullStrings("SELECT extname FROM pg_extension");
    postGisVersion =
        jdbcClient.sql("SELECT PostGIS_Version()").query(String.class).optional().orElse(null);
  }

  @When("a client requests the public system health endpoint")
  public void clientRequestsPublicSystemHealthEndpoint() throws IOException, InterruptedException {
    lastPublicResponse = get(serverPort, "/api/v1/health");
  }

  @When("an operator queries the liveness and readiness probes on the internal management port")
  public void operatorQueriesLivenessAndReadinessProbes() throws IOException, InterruptedException {
    lastLivenessResponse = get(managementPort, "/actuator/health/liveness");
    lastReadinessResponse = get(managementPort, "/actuator/health/readiness");
  }

  @When("a client attempts a plaintext JDBC connection without TLS")
  public void clientAttemptsPlaintextJdbcConnectionWithoutTls() {
    lastPlaintextConnectionError = null;
    String url = PostgisTestContainer.plaintextJdbcUrl() + "&user=merkhet";
    try (Connection connection = DriverManager.getConnection(url)) {
      throw new AssertionError(
          "Expected PostgreSQL to reject plaintext JDBC connection, but connected to "
              + connection.getMetaData().getURL());
    } catch (SQLException ex) {
      lastPlaintextConnectionError = ex;
    }
  }

  @Then("Flyway migration {string} is recorded as applied")
  public void flywayMigrationIsRecordedAsApplied(String migrationScript) {
    assertThat(requireNonNull(appliedMigrations, "appliedMigrations")).contains(migrationScript);
  }

  @Then("the {string} extension is installed and queryable")
  public void extensionIsInstalledAndQueryable(String extensionName) {
    assertThat(requireNonNull(installedExtensions, "installedExtensions")).contains(extensionName);
    assertThat(postGisVersion).isNotBlank();
  }

  @Then("the public health response has HTTP status {int} and JSON content type")
  public void publicHealthResponseHasStatusAndJsonContentType(int expectedStatus) {
    HttpResponse<String> response = requireNonNull(lastPublicResponse, "lastPublicResponse");
    assertThat(response.statusCode()).isEqualTo(expectedStatus);
    assertThat(response.headers().firstValue("Content-Type"))
        .isPresent()
        .get()
        .asString()
        .startsWith("application/json");
  }

  @Then(
      "the public health payload identifies service {string} with status {string} and a valid UTC"
          + " serverTime")
  public void publicHealthPayloadMatchesContract(String expectedService, String expectedStatus) {
    HttpResponse<String> response = requireNonNull(lastPublicResponse, "lastPublicResponse");
    Map<String, Object> body = parseJsonObject(response.body());
    assertThat(body).containsOnlyKeys("service", "status", "serverTime");
    assertThat(body.get("service")).isEqualTo(expectedService);
    assertThat(body.get("status")).isEqualTo(expectedStatus);
    assertValidUtcTimestamp(String.valueOf(body.get("serverTime")));
  }

  @Then("the response includes a non-empty {string} correlation header")
  public void responseIncludesNonEmptyCorrelationHeader(String headerName) {
    HttpResponse<String> response = requireNonNull(lastPublicResponse, "lastPublicResponse");
    assertThat(response.headers().firstValue(headerName)).isPresent().get().asString().isNotBlank();
  }

  @Then("the public health response body contains no internal database or stacktrace details")
  public void publicHealthResponseContainsNoInternalLeakage() {
    HttpResponse<String> response = requireNonNull(lastPublicResponse, "lastPublicResponse");
    assertThat(response.body())
        .doesNotContainIgnoringCase("postgres")
        .doesNotContainIgnoringCase("postgis")
        .doesNotContainIgnoringCase("jdbc")
        .doesNotContainIgnoringCase("sql")
        .doesNotContainIgnoringCase("exception")
        .doesNotContainIgnoringCase("stacktrace")
        .doesNotContainIgnoringCase("password")
        .doesNotContain("at org.");
  }

  @Then("both probes return HTTP status {int} with overall status {string}")
  public void bothProbesReturnStatusWithOverallStatus(int expectedHttpStatus, String expectedUp) {
    assertProbeStatus(
        requireNonNull(lastLivenessResponse, "lastLivenessResponse"),
        expectedHttpStatus,
        expectedUp);
    assertProbeStatus(
        requireNonNull(lastReadinessResponse, "lastReadinessResponse"),
        expectedHttpStatus,
        expectedUp);
  }

  @Then("the readiness probe reports {string} for components {string}, {string}, and {string}")
  public void readinessProbeReportsUpForComponents(
      String expectedStatus, String first, String second, String third) {
    HttpResponse<String> readiness = requireNonNull(lastReadinessResponse, "lastReadinessResponse");
    Map<String, Object> body = parseJsonObject(readiness.body());
    Map<String, Object> components = requireMap(body.get("components"), "components");
    assertComponentStatus(components, first, expectedStatus);
    assertComponentStatus(components, second, expectedStatus);
    assertComponentStatus(components, third, expectedStatus);
  }

  @Then("requesting Actuator health on the public HTTP port returns HTTP status {int}")
  public void actuatorHealthOnPublicPortReturnsStatus(int expectedStatus)
      throws IOException, InterruptedException {
    HttpResponse<String> response = get(serverPort, "/actuator/health");
    assertThat(response.statusCode()).isEqualTo(expectedStatus);
  }

  @Then("PostgreSQL rejects the plaintext connection attempt with an SQL error")
  public void postgresRejectsPlaintextConnectionWithSqlError() {
    SQLException error =
        requireNonNull(lastPlaintextConnectionError, "lastPlaintextConnectionError");
    assertThat(error.getMessage()).isNotBlank();
  }

  private static HttpResponse<String> get(int port, String path)
      throws IOException, InterruptedException {
    HttpRequest request =
        HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build();
    try (HttpClient client = HttpClient.newHttpClient()) {
      return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
  }

  private static Map<String, Object> parseJsonObject(String json) {
    return JSON_MAPPER.readValue(json, MAP_TYPE);
  }

  private static void assertValidUtcTimestamp(String rawTimestamp) {
    OffsetDateTime parsed = OffsetDateTime.parse(rawTimestamp);
    assertThat(parsed.getOffset()).isEqualTo(ZoneOffset.UTC);
  }

  private static void assertProbeStatus(
      HttpResponse<String> response, int expectedHttpStatus, String expectedStatus) {
    assertThat(response.statusCode()).isEqualTo(expectedHttpStatus);
    Map<String, Object> body = parseJsonObject(response.body());
    assertThat(body.get("status")).isEqualTo(expectedStatus);
  }

  private List<String> queryNonNullStrings(String sql) {
    return jdbcClient.sql(sql).query(String.class).list().stream()
        .filter(Objects::nonNull)
        .toList();
  }

  private static void assertComponentStatus(
      Map<String, Object> components, String componentName, String expectedStatus) {
    Map<String, Object> component = requireMap(components.get(componentName), componentName);
    assertThat(component.get("status"))
        .as("status for %s", componentName)
        .isEqualTo(expectedStatus);
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> requireMap(@Nullable Object value, String name) {
    if (!(value instanceof Map<?, ?>)) {
      throw new AssertionError("Expected JSON object for " + name + " but got: " + value);
    }
    return (Map<String, Object>) value;
  }

  private static <T> T requireNonNull(@Nullable T value, String name) {
    if (value == null) {
      throw new AssertionError("Expected " + name + " to be initialized before assertion");
    }
    return value;
  }

  private static TypeReference<Map<String, Object>> mapTypeReference() {
    return new TypeReference<>() {};
  }
}
