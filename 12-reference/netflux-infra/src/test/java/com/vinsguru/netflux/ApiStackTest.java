package com.vinsguru.netflux;

import com.vinsguru.netflux.config.AppConfig;
import org.junit.jupiter.api.Test;
import software.amazon.awscdk.assertions.Match;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ApiStackTest {

    private final AppConfig config = TestApps.devConfig();

    @Test
    void validatesJwtsAgainstTheJwksIssuer() {
        var template = TestApps.template(TestApps.devApp(), config.api().stackId());

        template.hasResourceProperties("AWS::ApiGatewayV2::Api", Map.of(
                "Name", config.api().apiName(),
                "ProtocolType", "HTTP"));
        template.hasResourceProperties("AWS::ApiGatewayV2::Authorizer", Map.of(
                "AuthorizerType", "JWT",
                "JwtConfiguration", Map.of(
                        "Audience", List.of(config.auth().audience()),
                        "Issuer", Map.of("Fn::Join", List.of("", List.of("https://", Match.anyValue()))))));
        template.resourceCountIs("AWS::ApiGatewayV2::VpcLink", 1);
    }

    @Test
    void writesJsonAccessLogsFromTheLiveDefaultStage() {
        var api = config.api();
        var template = TestApps.template(TestApps.devApp(), api.stackId());

        template.resourceCountIs("AWS::ApiGatewayV2::Stage", 1);
        // The logical ID of CDK's own default stage, so the deployed $default stage updates in place.
        template.templateMatches(Map.of("Resources", Map.of(
                "NetfluxApiDefaultStage488E5AEC", Match.objectLike(Map.of(
                        "Type", "AWS::ApiGatewayV2::Stage",
                        "Properties", Match.objectLike(Map.of(
                                "StageName", api.defaultStageName(),
                                "AutoDeploy", true,
                                "AccessLogSettings", Map.of(
                                        "DestinationArn", Map.of("Fn::GetAtt", List.of(Match.stringLikeRegexp("NetfluxApiAccessLogs.*"), "Arn")),
                                        "Format", Match.serializedJson(api.accessLogFields())))))))));
        template.hasResource("AWS::Logs::LogGroup", Map.of(
                "Properties", Match.objectLike(Map.of(
                        "LogGroupName", api.accessLogGroupName(),
                        "RetentionInDays", 7)),
                "DeletionPolicy", "Delete"));
        List.of("routeKey", "status", "integrationErrorMessage", "authorizerError")
                .forEach(field -> assertTrue(api.accessLogFields().containsKey(field), field));
    }

    @Test
    void protectsServiceRoutesAndSetsUserIdFromToken() {
        var template = TestApps.template(TestApps.devApp(), config.api().stackId());

        config.services()
                .forEach(service -> service.api().protectedRoutes()
                        .forEach(route -> template.hasResourceProperties("AWS::ApiGatewayV2::Route", Map.of(
                                "RouteKey", String.format("%s %s", route.method(), route.path()),
                                "AuthorizationType", "JWT"))));
        template.resourcePropertiesCountIs("AWS::ApiGatewayV2::Integration", Map.of(
                "ConnectionType", "VPC_LINK",
                "RequestParameters", Map.of(
                        String.format("overwrite:header.%s", config.api().userIdHeader()),
                        String.format("$context.%s", config.api().userIdClaimVariable()))), config.services().size());
    }

    @Test
    void leavesLoginAndRegisterPublicAndStripsUserId() {
        var template = TestApps.template(TestApps.devApp(), config.api().stackId());

        config.services()
                .forEach(service -> service.api().publicRoutes()
                        .forEach(route -> template.hasResourceProperties("AWS::ApiGatewayV2::Route", Map.of(
                                "RouteKey", String.format("%s %s", route.method(), route.path()),
                                "AuthorizationType", "NONE"))));
        template.resourcePropertiesCountIs("AWS::ApiGatewayV2::Integration", Map.of(
                "RequestParameters", Map.of(String.format("remove:header.%s", config.api().userIdHeader()), "")), 1);
        template.resourcePropertiesCountIs("AWS::ApiGatewayV2::Route", Map.of("AuthorizationType", "NONE"), 2);
    }
}
