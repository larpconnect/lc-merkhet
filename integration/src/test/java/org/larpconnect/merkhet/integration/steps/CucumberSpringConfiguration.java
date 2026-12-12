package org.larpconnect.merkhet.integration.steps;

import io.cucumber.spring.CucumberContextConfiguration;
import org.larpconnect.merkhet.app.MerkhetApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Boots {@link MerkhetApplication} on randomized public and management ports for Cucumber tests.
 */
@CucumberContextConfiguration
@SpringBootTest(
    classes = {MerkhetApplication.class, ToggleableHealthTestConfiguration.class},
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "management.server.port=0")
public class CucumberSpringConfiguration {

  @DynamicPropertySource
  static void registerDatasourceProperties(DynamicPropertyRegistry registry) {
    PostgisTestContainer.registerProperties(registry);
  }
}
