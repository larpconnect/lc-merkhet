package org.larpconnect.merkhet.test.fixtures.cycle.left;

import org.larpconnect.merkhet.test.fixtures.cycle.right.CycleRight;

public final class CycleLeft {
  public String ping(CycleRight right) {
    return right.name();
  }

  public String name() {
    return "left";
  }
}
