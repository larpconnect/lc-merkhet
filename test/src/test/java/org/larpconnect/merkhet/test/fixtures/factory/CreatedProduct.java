package org.larpconnect.merkhet.test.fixtures.factory;

public final class CreatedProduct extends AbstractProduct {
  private String name;

  public CreatedProduct(String name) {
    this.name = name;
  }

  public void configure(String suffix) {
    this.name = this.name + suffix;
  }

  public String name() {
    return name;
  }
}
