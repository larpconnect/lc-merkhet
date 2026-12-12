package org.larpconnect.merkhet.test.fixtures.factory;

public final class CustomDomainException extends RuntimeException {
  private static final long serialVersionUID = 1L;

  public CustomDomainException(String message) {
    super(message);
  }
}
