package org.larpconnect.merkhet.test;

import java.security.SecureRandom;
import java.util.Base64;

/** Generates runtime-only high-entropy credentials for ephemeral test fixtures. */
public final class EphemeralCredentials {

  private static final int PASSWORD_BYTE_LENGTH = 32;
  private static final SecureRandom SECURE_RANDOM = new SecureRandom();
  private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();

  private EphemeralCredentials() {}

  /** Generates a fresh 256-bit URL-safe base64-encoded password. */
  public static String generatePassword() {
    byte[] bytes = new byte[PASSWORD_BYTE_LENGTH];
    SECURE_RANDOM.nextBytes(bytes);
    return URL_ENCODER.encodeToString(bytes);
  }
}
