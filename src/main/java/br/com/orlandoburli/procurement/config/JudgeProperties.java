package br.com.orlandoburli.procurement.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Which share of real answers a second model grades, and which model. 0 turns it off. */
@ConfigurationProperties("procurement.judge")
public record JudgeProperties(@DefaultValue("0.05") double sampleRate, @DefaultValue("kimi-k3.1-pro") String model) {
}
