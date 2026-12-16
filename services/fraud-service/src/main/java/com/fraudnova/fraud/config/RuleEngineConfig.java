package com.fraudnova.fraud.config;

import com.fraudnova.fraud.engine.FailedAttemptsRule;
import com.fraudnova.fraud.engine.FraudRule;
import com.fraudnova.fraud.engine.HighAmountRule;
import com.fraudnova.fraud.engine.HighFrequencyRule;
import com.fraudnova.fraud.engine.RapidTransactionsRule;
import com.fraudnova.fraud.engine.RepeatedSameAmountRule;
import com.fraudnova.fraud.engine.RuleEngine;
import com.fraudnova.fraud.engine.UnusualLocationRule;
import com.fraudnova.fraud.policy.RiskDecisionPolicy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/** Wires the framework-free rule engine and decision policy as Spring beans. To add a rule: write the class and list it here. */
@Configuration
public class RuleEngineConfig {

    @Bean
    RuleEngine ruleEngine() {
        List<FraudRule> rules = List.of(
                new HighAmountRule(),
                new RapidTransactionsRule(),
                new RepeatedSameAmountRule(),
                new UnusualLocationRule(),
                new FailedAttemptsRule(),
                new HighFrequencyRule());
        return new RuleEngine(rules);
    }

    @Bean
    RiskDecisionPolicy riskDecisionPolicy() {
        return new RiskDecisionPolicy();
    }
}
