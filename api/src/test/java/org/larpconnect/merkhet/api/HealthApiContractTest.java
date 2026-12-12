package org.larpconnect.merkhet.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.lang.reflect.Method;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.larpconnect.merkhet.api.generated.api.HealthApi;
import org.larpconnect.merkhet.api.generated.model.HealthResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import tools.jackson.databind.json.JsonMapper;

class HealthApiContractTest {

  @Test
  void healthApiDeclaresGetSystemHealthContract() throws NoSuchMethodException {
    Method method = HealthApi.class.getMethod("getSystemHealth");
    RequestMapping mapping = method.getAnnotation(RequestMapping.class);

    assertThat(HealthApi.class).isInterface();
    assertThat(HealthApi.PATH_GET_SYSTEM_HEALTH).isEqualTo("/api/v1/health");
    assertThat(method.getReturnType()).isEqualTo(ResponseEntity.class);
    assertThat(mapping).isNotNull();
    assertThat(mapping.method()).containsExactly(RequestMethod.GET);
    assertThat(mapping.value()).containsExactly("/api/v1/health");
    assertThat(mapping.produces()).containsExactly("application/json");
  }

  @Test
  void healthResponseIsRecordWithRequiredUtcContractAndEnums() {
    OffsetDateTime now = OffsetDateTime.of(2026, 12, 11, 7, 15, 0, 0, ZoneOffset.UTC);
    HealthResponse response =
        new HealthResponse(HealthResponse.ServiceEnum.LARP_SYNC, HealthResponse.StatusEnum.OK, now);

    assertThat(HealthResponse.class.isRecord()).isTrue();
    assertThat(response.service()).isEqualTo(HealthResponse.ServiceEnum.LARP_SYNC);
    assertThat(response.service().getValue()).isEqualTo("LarpSync");
    assertThat(response.status()).isEqualTo(HealthResponse.StatusEnum.OK);
    assertThat(response.status().getValue()).isEqualTo("ok");
    assertThat(response.serverTime()).isEqualTo(now);
    assertThat(HealthResponse.ServiceEnum.values())
        .containsExactly(HealthResponse.ServiceEnum.LARP_SYNC);
    assertThat(HealthResponse.StatusEnum.values())
        .containsExactly(HealthResponse.StatusEnum.OK, HealthResponse.StatusEnum.DEGRADED);
    assertThat(HealthResponse.ServiceEnum.fromValue("LarpSync"))
        .isEqualTo(HealthResponse.ServiceEnum.LARP_SYNC);
    assertThat(HealthResponse.StatusEnum.fromValue("degraded"))
        .isEqualTo(HealthResponse.StatusEnum.DEGRADED);
    assertThatThrownBy(() -> HealthResponse.ServiceEnum.fromValue("unknown"))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> HealthResponse.StatusEnum.fromValue("unknown"))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void healthResponseSerializesAndDeserializesWithJackson3() {
    JsonMapper mapper = JsonMapper.builder().build();
    OffsetDateTime now = OffsetDateTime.of(2026, 12, 11, 7, 15, 30, 0, ZoneOffset.UTC);
    HealthResponse response =
        new HealthResponse(
            HealthResponse.ServiceEnum.LARP_SYNC, HealthResponse.StatusEnum.DEGRADED, now);

    String json = mapper.writeValueAsString(response);
    HealthResponse roundTrip = mapper.readValue(json, HealthResponse.class);

    assertThat(json)
        .contains(
            "\"service\":\"LarpSync\"",
            "\"status\":\"degraded\"",
            "\"serverTime\":\"2026-12-11T07:15:30Z\"");
    assertThat(roundTrip.service()).isEqualTo(HealthResponse.ServiceEnum.LARP_SYNC);
    assertThat(roundTrip.status()).isEqualTo(HealthResponse.StatusEnum.DEGRADED);
    assertThat(roundTrip.serverTime().toInstant()).isEqualTo(now.toInstant());
  }
}
