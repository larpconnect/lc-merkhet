package org.larpconnect.merkhet.app.logging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class CorrelationIdFilterTest {

  private final CorrelationIdFilter filter = new CorrelationIdFilter();

  @AfterEach
  void clearMdc() {
    MDC.clear();
  }

  @Test
  void acceptsValidIncomingRequestIdAndClearsMdcAfterCompletion()
      throws ServletException, IOException {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader(CorrelationIdFilter.HEADER_NAME, "req_123-abc.XYZ");
    MockHttpServletResponse response = new MockHttpServletResponse();
    AtomicReference<String> observedMdc = new AtomicReference<>();

    filter.doFilter(
        request, response, (req, res) -> observedMdc.set(MDC.get(CorrelationIdFilter.MDC_KEY)));

    assertThat(observedMdc.get()).isEqualTo("req_123-abc.XYZ");
    assertThat(response.getHeader(CorrelationIdFilter.HEADER_NAME)).isEqualTo("req_123-abc.XYZ");
    assertThat(MDC.get(CorrelationIdFilter.MDC_KEY)).isNull();
  }

  @Test
  void acceptsBoundaryLength1AndLength64RequestIds() throws ServletException, IOException {
    for (String validId : new String[] {"a", "a".repeat(64)}) {
      MockHttpServletRequest request = new MockHttpServletRequest();
      request.addHeader(CorrelationIdFilter.HEADER_NAME, validId);
      MockHttpServletResponse response = new MockHttpServletResponse();
      AtomicReference<String> observedMdc = new AtomicReference<>();

      filter.doFilter(
          request, response, (req, res) -> observedMdc.set(MDC.get(CorrelationIdFilter.MDC_KEY)));

      assertThat(observedMdc.get()).isEqualTo(validId);
      assertThat(response.getHeader(CorrelationIdFilter.HEADER_NAME)).isEqualTo(validId);
      assertThat(MDC.get(CorrelationIdFilter.MDC_KEY)).isNull();
    }
  }

  @Test
  void generatesUuidWhenHeaderIsMissing() throws ServletException, IOException {
    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpServletResponse response = new MockHttpServletResponse();
    AtomicReference<String> observedMdc = new AtomicReference<>();

    filter.doFilter(
        request, response, (req, res) -> observedMdc.set(MDC.get(CorrelationIdFilter.MDC_KEY)));

    String generated = response.getHeader(CorrelationIdFilter.HEADER_NAME);
    assertThat(generated).isNotBlank();
    assertThat(UUID.fromString(generated)).isNotNull();
    assertThat(observedMdc.get()).isEqualTo(generated);
    assertThat(MDC.get(CorrelationIdFilter.MDC_KEY)).isNull();
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "bad/id with spaces", "id\r\nX-Injected: 1"})
  void generatesUuidWhenHeaderIsInvalid(String invalidHeader) throws ServletException, IOException {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader(CorrelationIdFilter.HEADER_NAME, invalidHeader);
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, (req, res) -> {});

    String generated = response.getHeader(CorrelationIdFilter.HEADER_NAME);
    assertThat(generated).isNotEqualTo(invalidHeader);
    assertThat(UUID.fromString(generated)).isNotNull();
    assertThat(MDC.get(CorrelationIdFilter.MDC_KEY)).isNull();
  }

  @Test
  void generatesUuidWhenHeaderExceeds64Characters() throws ServletException, IOException {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader(CorrelationIdFilter.HEADER_NAME, "a".repeat(65));
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, (req, res) -> {});

    String generated = response.getHeader(CorrelationIdFilter.HEADER_NAME);
    assertThat(generated).hasSize(36);
    assertThat(UUID.fromString(generated)).isNotNull();
    assertThat(MDC.get(CorrelationIdFilter.MDC_KEY)).isNull();
  }

  @Test
  void clearsMdcEvenWhenFilterChainThrows() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader(CorrelationIdFilter.HEADER_NAME, "valid-id-1");
    MockHttpServletResponse response = new MockHttpServletResponse();
    FilterChain failingChain =
        (req, res) -> {
          assertThat(MDC.get(CorrelationIdFilter.MDC_KEY)).isEqualTo("valid-id-1");
          throw new ServletException("boom");
        };

    assertThatThrownBy(() -> filter.doFilter(request, response, failingChain))
        .isInstanceOf(ServletException.class);
    assertThat(MDC.get(CorrelationIdFilter.MDC_KEY)).isNull();
  }
}
