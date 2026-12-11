package com.vinsguru.netflux.config;

import java.util.Map;

public record ApiConfig(String stackId,
                        String apiConstructId,
                        String apiName,
                        String defaultStageConstructId,
                        String defaultStageName,
                        String accessLogsConstructId,
                        String accessLogGroupName,
                        Map<String, String> accessLogFields,
                        String vpcLinkConstructId,
                        String vpcLinkName,
                        String authorizerConstructId,
                        String authorizerName,
                        String userIdHeader,
                        String userIdClaimVariable) {
}
