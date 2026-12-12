package org.larpconnect.merkhet.test.fixtures.sameimport;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

@Configuration(proxyBeanMethods = false)
@Import({HelperConfiguration.class, java.lang.String.class})
public class SameModuleImportConfiguration {}
