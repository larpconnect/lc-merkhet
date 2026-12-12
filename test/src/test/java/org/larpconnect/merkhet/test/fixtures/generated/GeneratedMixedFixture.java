package org.larpconnect.merkhet.test.fixtures.generated;

import org.larpconnect.merkhet.test.fixtures.factory.Collaborator;
import org.larpconnect.merkhet.test.fixtures.factory.CreatedProduct;

public final class GeneratedMixedFixture {
  public CreatedProduct createAndNotify(Collaborator collaborator) {
    CreatedProduct product = new CreatedProduct("generated");
    collaborator.assist(product.name());
    return product;
  }
}
