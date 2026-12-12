package org.larpconnect.merkhet.test.fixtures.acyclic.a;

import org.larpconnect.merkhet.test.fixtures.acyclic.b.AcyclicB;

public final class AcyclicA {
  public String readFromB(AcyclicB target) {
    return target.value();
  }
}
