package org.larpconnect.merkhet.app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

/** Runnable Spring Boot application entrypoint for Merkhet. */
@SpringBootApplication(scanBasePackageClasses = MerkhetApplication.class)
@Import(MerkhetApplicationConfiguration.class)
public class MerkhetApplication {

  /**
   * Launches the Merkhet Spring Boot application.
   *
   * @param args CLI arguments
   */
  public static void main(String[] args) {
    SpringApplication.run(MerkhetApplication.class, args);
  }
}
