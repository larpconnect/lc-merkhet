package org.larpconnect.merkhet.test.fixtures.cycle.right;

import org.larpconnect.merkhet.test.fixtures.cycle.left.CycleLeft;

public final class CycleRight {
  public String pong(CycleLeft left) {
    return left.name();
  }

  public String name() {
    return "right";
  }
}
