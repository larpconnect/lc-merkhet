package org.larpconnect.merkhet.test.fixtures.factory;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class PureFactoryFixture implements GenericFactory<CreatedProduct> {

  @Override
  public CreatedProduct buildDefault() {
    return new CreatedProduct("default");
  }

  public CreatedProduct createAndConfigure(String rawName) {
    String cleanName = Objects.requireNonNull(rawName).trim();
    CreatedProduct product = new CreatedProduct(cleanName);
    product.configure("-ok");
    product.markLabel(cleanName);
    return product;
  }

  public List<String> createCollectionAndCallCollaborator(Collaborator collaborator) {
    List<String> items = new ArrayList<>();
    items.add(collaborator.assist("collection"));
    return items;
  }

  public String throwExceptionAfterCollaborator(Collaborator collaborator, boolean fail) {
    String result = collaborator.assist("check");
    if (fail) {
      throw new CustomDomainException(result);
    }
    return result;
  }

  public Runnable buildLambda(Collaborator collaborator) {
    return () -> collaborator.assist("lambda");
  }
}
