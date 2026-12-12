package org.larpconnect.merkhet.integration.steps;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.JdbcDatabaseContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.containers.wait.strategy.WaitStrategy;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.MountableFile;

/**
 * Singleton Testcontainers 2.x PostgreSQL 18 + PostGIS fixture using runtime-generated ephemeral
 * mTLS scoped to {@code :integration}.
 */
public final class PostgisTestContainer {

  private static final String IMAGE = "postgis/postgis:18-3.6-alpine";
  private static final String DATABASE_NAME = "merkhet";
  private static final String USERNAME = "merkhet";
  private static final String CONTAINER_CA_CERT = "/certs/postgres/ca.crt";
  private static final String CONTAINER_SERVER_CERT = "/certs/postgres/server.crt";
  private static final String CONTAINER_SERVER_KEY = "/certs/postgres/server.key";
  private static final String CONTAINER_PG_HBA = "/etc/postgresql/pg_hba.conf";
  private static final String CONTAINER_PG_IDENT = "/etc/postgresql/pg_ident.conf";
  private static final int MODE_READ_ALL = 0444;
  private static final int MODE_OWNER_RW = 0600;
  private static final int MODE_OWNER_RW_READ_ALL = 0644;
  private static final String ENTRYPOINT_WRAPPER =
      "chown 70:70 "
          + CONTAINER_SERVER_KEY
          + " && chmod 0600 "
          + CONTAINER_SERVER_KEY
          + " && exec docker-entrypoint.sh \"$@\"";
  private static final MtlsPostgresContainer CONTAINER = createStartedContainer();

  private PostgisTestContainer() {}

  /**
   * Binds Spring datasource properties to the running mTLS PostGIS container.
   *
   * @param registry Spring dynamic property registry
   */
  public static void registerProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", CONTAINER::getJdbcUrl);
    registry.add("spring.datasource.username", CONTAINER::getUsername);
    registry.add("spring.datasource.password", CONTAINER::getPassword);
  }

  /**
   * Returns a plaintext ({@code sslmode=disable}) JDBC URL targeting the running PostgreSQL
   * container, used to verify that non-TLS connections are rejected.
   *
   * @return plaintext JDBC URL
   */
  public static String plaintextJdbcUrl() {
    return "jdbc:postgresql://"
        + CONTAINER.getHost()
        + ":"
        + CONTAINER.getMappedPort(PostgreSQLContainer.POSTGRESQL_PORT)
        + "/"
        + DATABASE_NAME
        + "?sslmode=disable";
  }

  private static MtlsPostgresContainer createStartedContainer() {
    DockerImageName imageName = parsePostgisImage();
    String containerHost = DockerClientFactory.instance().dockerHostIpAddress();
    EphemeralMtlsCertificates certificates = EphemeralMtlsCertificates.generate(containerHost);
    MtlsPostgresContainer container = createContainer(imageName, certificates);
    configureAndStart(container, certificates);
    return container;
  }

  private static DockerImageName parsePostgisImage() {
    return DockerImageName.parse(IMAGE).asCompatibleSubstituteFor("postgres");
  }

  private static MtlsPostgresContainer createContainer(
      DockerImageName imageName, EphemeralMtlsCertificates certificates) {
    return new MtlsPostgresContainer(imageName, certificates);
  }

  private static void configureAndStart(
      MtlsPostgresContainer container, EphemeralMtlsCertificates certificates) {
    container
        .withDatabaseName(DATABASE_NAME)
        .withUsername(USERNAME)
        .waitingFor(mtlsWaitStrategy())
        .withCopyToContainer(
            Transferable.of(readBytes(certificates.caCertPath()), MODE_READ_ALL), CONTAINER_CA_CERT)
        .withCopyToContainer(
            Transferable.of(readBytes(certificates.serverCertPath()), MODE_READ_ALL),
            CONTAINER_SERVER_CERT)
        .withCopyToContainer(
            Transferable.of(readBytes(certificates.serverKeyPath()), MODE_OWNER_RW),
            CONTAINER_SERVER_KEY)
        .withCopyFileToContainer(
            MountableFile.forHostPath(resolvePostgresConfig("pg_hba.conf"), MODE_OWNER_RW_READ_ALL),
            CONTAINER_PG_HBA)
        .withCopyFileToContainer(
            MountableFile.forHostPath(
                resolvePostgresConfig("pg_ident.conf"), MODE_OWNER_RW_READ_ALL),
            CONTAINER_PG_IDENT)
        .withCreateContainerCmdModifier(
            cmd -> cmd.withEntrypoint("/bin/sh", "-c", ENTRYPOINT_WRAPPER, "sh"))
        .start();
  }

  private static WaitStrategy mtlsWaitStrategy() {
    return Wait.forLogMessage(".*database system is ready to accept connections.*\\n", 2)
        .withStartupTimeout(Duration.ofSeconds(60));
  }

  private static byte[] readBytes(Path path) {
    try {
      return Files.readAllBytes(path);
    } catch (IOException ex) {
      throw new IllegalStateException("Failed to read certificate artifact: " + path, ex);
    }
  }

  private static Path resolvePostgresConfig(String fileName) {
    Path current = Path.of("").toAbsolutePath();
    for (int depth = 0; depth < 6 && current != null; depth++) {
      Path candidate = current.resolve("infra").resolve("postgres").resolve(fileName);
      if (Files.isRegularFile(candidate)) {
        return candidate;
      }
      current = current.getParent();
    }
    throw new IllegalStateException("Could not locate infra/postgres/" + fileName);
  }

  /** Named PostgreSQL container subclass enforcing passwordless TLS 1.3 mTLS configuration. */
  private static final class MtlsPostgresContainer extends PostgreSQLContainer {

    private final EphemeralMtlsCertificates certificates;

    private MtlsPostgresContainer(
        DockerImageName imageName, EphemeralMtlsCertificates certificates) {
      super(imageName);
      this.certificates = certificates;
    }

    @Override
    protected void configure() {
      withUrlParam("loggerLevel", "OFF");
      addEnv("POSTGRES_DB", getDatabaseName());
      addEnv("POSTGRES_USER", getUsername());
      addEnv("POSTGRES_HOST_AUTH_METHOD", "trust");
      setCommand(
          "postgres",
          "-c",
          "fsync=off",
          "-c",
          "ssl=on",
          "-c",
          "ssl_cert_file=" + CONTAINER_SERVER_CERT,
          "-c",
          "ssl_key_file=" + CONTAINER_SERVER_KEY,
          "-c",
          "ssl_ca_file=" + CONTAINER_CA_CERT,
          "-c",
          "ssl_min_protocol_version=TLSv1.3",
          "-c",
          "hba_file=" + CONTAINER_PG_HBA,
          "-c",
          "ident_file=" + CONTAINER_PG_IDENT);
    }

    @Override
    public String getPassword() {
      return "";
    }

    @Override
    public String getJdbcUrl() {
      return "jdbc:postgresql://"
          + getHost()
          + ":"
          + getMappedPort(POSTGRESQL_PORT)
          + "/"
          + getDatabaseName()
          + "?sslmode=verify-full&sslrootcert="
          + certificates.caCertPath().toAbsolutePath()
          + "&sslcert="
          + certificates.clientCertPath().toAbsolutePath()
          + "&sslkey="
          + certificates.clientKeyPath().toAbsolutePath();
    }

    @Override
    protected void waitUntilContainerStarted() {
      getWaitStrategy().waitUntilReady(this);
      verifyMtlsReadiness();
    }

    @Override
    public boolean equals(@Nullable Object other) {
      if (!(other instanceof MtlsPostgresContainer that)) {
        return false;
      }
      return super.equals(other) && Objects.equals(certificates, that.certificates);
    }

    @Override
    public int hashCode() {
      return Objects.hash(super.hashCode(), certificates);
    }

    private void verifyMtlsReadiness() {
      long deadlineNanos = System.nanoTime() + Duration.ofSeconds(15).toNanos();
      Exception lastFailure = null;
      while (System.nanoTime() < deadlineNanos) {
        try (Connection connection = createConnection("");
            Statement statement = connection.createStatement()) {
          statement.execute(getTestQueryString());
          return;
        } catch (SQLException | JdbcDatabaseContainer.NoDriverFoundException ex) {
          lastFailure = ex;
          pauseBriefly();
        }
      }
      throw new IllegalStateException(
          "PostgreSQL mTLS readiness check failed for " + getJdbcUrl(), lastFailure);
    }

    private static void pauseBriefly() {
      try {
        Thread.sleep(100);
      } catch (InterruptedException ex) {
        Thread.currentThread().interrupt();
        throw new IllegalStateException("Interrupted waiting for PostgreSQL mTLS readiness", ex);
      }
    }
  }
}
