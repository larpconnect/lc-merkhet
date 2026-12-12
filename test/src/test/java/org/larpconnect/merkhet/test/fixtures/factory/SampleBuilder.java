package org.larpconnect.merkhet.test.fixtures.factory;

public final class SampleBuilder {

  public CreatedProduct buildWithCollaborator(Collaborator collaborator) {
    CreatedProduct product = new CreatedProduct("built");
    collaborator.assist(product.name());
    return product;
  }
}
