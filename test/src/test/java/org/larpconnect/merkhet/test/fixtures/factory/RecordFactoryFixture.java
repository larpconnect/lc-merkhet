package org.larpconnect.merkhet.test.fixtures.factory;

public record RecordFactoryFixture(String id) {

  public CreatedProduct createWithCollaborator(Collaborator collaborator) {
    CreatedProduct product = new CreatedProduct(id);
    collaborator.assist(product.name());
    return product;
  }
}
