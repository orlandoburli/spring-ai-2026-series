package br.com.orlandoburli.procurement.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.resilience.annotation.EnableResilientMethods;

/** Turns on @Retryable and @ConcurrencyLimit. */
@Configuration(proxyBeanMethods = false)
@EnableResilientMethods
@EnableConfigurationProperties({ ModelCallProperties.class, BudgetProperties.class, ApiProperties.class, JudgeProperties.class })
public class ResilienceConfiguration {
}
