package org.larpconnect.merkhet.test;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Base64;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class EphemeralCredentialsTest {

  @Test
  void generatePasswordProducesHighEntropyUrlSafeCredentials() {
    String password = EphemeralCredentials.generatePassword();

    assertThat(password).isNotBlank();
    assertThat(password).matches("^[A-Za-z0-9_-]{43}$");
    assertThat(Base64.getUrlDecoder().decode(password)).hasSize(32);
  }

  @Test
  void generatePasswordProducesDistinctValuesAcrossInvocations() {
    Set<String> generated = new HashSet<>();
    for (int i = 0; i < 32; i++) {
      generated.add(EphemeralCredentials.generatePassword());
    }

    assertThat(generated).hasSize(32);
  }
}
