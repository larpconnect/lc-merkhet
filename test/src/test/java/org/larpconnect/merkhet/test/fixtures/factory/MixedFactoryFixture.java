package org.larpconnect.merkhet.test.fixtures.factory;

public final class MixedFactoryFixture {

  public CreatedProduct createAndCallCollaborator(Collaborator collaborator) {
    CreatedProduct product = new CreatedProduct("mixed");
    collaborator.assist(product.name());
    return product;
  }
}
