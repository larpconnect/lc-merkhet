package org.larpconnect.merkhet.app.logging;

import static net.logstash.logback.argument.StructuredArguments.kv;
import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.joran.JoranConfigurator;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.ConsoleAppender;
import ch.qos.logback.core.joran.spi.JoranException;
import ch.qos.logback.core.status.Status;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

class LogbackConfigTest {

  private static final JsonMapper JSON_MAPPER = JsonMapper.builder().build();

  @AfterEach
  void clearMdc() {
    MDC.clear();
  }

  @Test
  void emitsSingleLineJsonWithServiceMdcFieldsAndRedactsSecrets() throws Exception {
    LoggerContext context = new LoggerContext();
    context.setMDCAdapter(MDC.getMDCAdapter());
    try {
      ByteArrayOutputStream output = configureCapturingStdout(context);
      Logger testLogger = context.getLogger(LogbackConfigTest.class);

      MDC.put("requestId", "req-42");
      MDC.put("tenantId", "tenant-7");
      testLogger.info(
          "Auth failed: Bearer tok:with:colons Authorization: \"Basic dXNlcjpwYXNz\" "
              + "Cookie: session=\"quoted-secret\" Set-Cookie: sid=abc123; Path=/; HttpOnly "
              + "password=db-secret-pw secret=\"top-secret-val\" token=opaque-tok-999");

      Map<String, Object> parsed = parseSingleJsonLine(output);
      assertThat(parsed.get("service")).isEqualTo("merkhet");
      assertThat(parsed.get("requestId")).isEqualTo("req-42");
      assertThat(parsed.get("tenantId")).isEqualTo("tenant-7");

      String message = String.valueOf(parsed.get("message"));
      assertThat(message)
          .contains(
              "Bearer [REDACTED]",
              "Authorization: [REDACTED]",
              "Cookie: [REDACTED]",
              "Set-Cookie: [REDACTED]",
              "password=[REDACTED]",
              "secret=[REDACTED]",
              "token=[REDACTED]")
          .doesNotContain(
              "tok:with:colons",
              "dXNlcjpwYXNz",
              "quoted-secret",
              "abc123",
              "db-secret-pw",
              "top-secret-val",
              "opaque-tok-999");
    } finally {
      context.stop();
    }
  }

  @Test
  void redactsJsonEmbeddedSecretsWithoutBreakingJsonAndMasksPathFields() throws Exception {
    LoggerContext context = new LoggerContext();
    context.setMDCAdapter(MDC.getMDCAdapter());
    try {
      ByteArrayOutputStream output = configureCapturingStdout(context);
      Logger testLogger = context.getLogger(LogbackConfigTest.class);

      testLogger.info(
          "{\"password\":\"my-secret-pw\",\"token\":\"my-tok\"}",
          kv("password", "field-pw-1"),
          kv("secret", "field-sec-2"),
          kv("token", "field-tok-3"));

      Map<String, Object> parsed = parseSingleJsonLine(output);
      assertThat(parsed.get("password")).isEqualTo("[REDACTED]");
      assertThat(parsed.get("secret")).isEqualTo("[REDACTED]");
      assertThat(parsed.get("token")).isEqualTo("[REDACTED]");

      String embeddedJson = String.valueOf(parsed.get("message"));
      Map<String, Object> embedded =
          JSON_MAPPER.readValue(embeddedJson, new TypeReference<Map<String, Object>>() {});
      assertThat(embedded.get("password")).isEqualTo("[REDACTED]");
      assertThat(embedded.get("token")).isEqualTo("[REDACTED]");
      assertThat(embeddedJson).doesNotContain("my-secret-pw", "my-tok");
    } finally {
      context.stop();
    }
  }

  private static ByteArrayOutputStream configureCapturingStdout(LoggerContext context)
      throws IOException, JoranException {
    try (InputStream configStream =
        LogbackConfigTest.class.getResourceAsStream("/logback-spring.xml")) {
      assertThat(configStream).isNotNull();
      JoranConfigurator configurator = new JoranConfigurator();
      configurator.setContext(context);
      configurator.doConfigure(configStream);
    }

    List<Status> warningsOrErrors =
        context.getStatusManager().getCopyOfStatusList().stream()
            .filter(status -> status.getEffectiveLevel() >= Status.WARN)
            .toList();
    assertThat(warningsOrErrors)
        .withFailMessage(() -> "Logback status warnings/errors: " + warningsOrErrors)
        .isEmpty();

    Logger rootLogger = context.getLogger(Logger.ROOT_LOGGER_NAME);
    ConsoleAppender<ILoggingEvent> stdoutAppender =
        (ConsoleAppender<ILoggingEvent>) rootLogger.getAppender("STDOUT");
    assertThat(stdoutAppender).isNotNull();

    ByteArrayOutputStream output = new ByteArrayOutputStream();
    stdoutAppender.setOutputStream(output);
    return output;
  }

  private static Map<String, Object> parseSingleJsonLine(ByteArrayOutputStream output) {
    String rawOutput = output.toString(StandardCharsets.UTF_8);
    String[] lines = rawOutput.stripTrailing().split("\\R");
    assertThat(lines).hasSize(1);
    return JSON_MAPPER.readValue(lines[0], new TypeReference<Map<String, Object>>() {});
  }
}
