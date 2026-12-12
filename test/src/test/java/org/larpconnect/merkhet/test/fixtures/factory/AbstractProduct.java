package org.larpconnect.merkhet.test.fixtures.factory;

public abstract class AbstractProduct {
  private String label = "";

  public void markLabel(String label) {
    this.label = label;
  }

  public String label() {
    return label;
  }
}
