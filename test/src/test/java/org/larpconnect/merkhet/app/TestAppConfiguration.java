package org.larpconnect.merkhet.app;

import org.larpconnect.merkhet.common.CommonConfiguration;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

@Configuration(proxyBeanMethods = false)
@Import(CommonConfiguration.class)
public class TestAppConfiguration {}
