package org.larpconnect.merkhet.test.fixtures.scanning;

import org.larpconnect.merkhet.common.CommonConfiguration;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackageClasses = {CommonConfiguration.class})
public class EscapingSpringBootAppFixture {}
