package com.vinsguru.netflux.stacks;

import com.vinsguru.netflux.config.SamplingRuleConfig;
import com.vinsguru.netflux.config.SharedObservabilityConfig;
import software.amazon.awscdk.Stack;
import software.amazon.awscdk.StackProps;
import software.amazon.awscdk.services.applicationsignals.CfnDiscovery;
import software.amazon.awscdk.services.xray.CfnSamplingRule;
import software.constructs.Construct;

/**
 * Account- and region-wide observability: the one Application Signals discovery and the X-Ray
 * sampling rules every backend service reads. No L2 exists for either, so both are L1.
 */
public class SharedObservabilityStack extends Stack {

    public SharedObservabilityStack(final Construct scope,
                                    final String id,
                                    final StackProps props,
                                    final SharedObservabilityConfig config) {
        super(scope, id, props);

        CfnDiscovery.Builder.create(this, config.discoveryConstructId())
                .build();

        config.samplingRules()
                .forEach(rule -> samplingRule(config, rule));
    }

    private void samplingRule(final SharedObservabilityConfig config, final SamplingRuleConfig rule) {
        var wildcard = config.samplingRuleWildcard();
        CfnSamplingRule.Builder.create(this, rule.constructId())
                .samplingRule(CfnSamplingRule.SamplingRuleProperty.builder()
                        .ruleName(rule.ruleName())
                        .priority(rule.priority())
                        .urlPath(rule.urlPath())
                        .fixedRate(rule.fixedRate())
                        .reservoirSize(rule.reservoirSize())
                        .host(wildcard)
                        .httpMethod(wildcard)
                        .serviceName(wildcard)
                        .serviceType(wildcard)
                        .resourceArn(wildcard)
                        .version(config.samplingRuleVersion())
                        .build())
                .build();
    }
}
