package com.vinsguru.netflux.stacks;

import com.vinsguru.netflux.config.ApiConfig;
import com.vinsguru.netflux.config.AppConfig;
import com.vinsguru.netflux.config.RouteConfig;
import com.vinsguru.netflux.config.ServiceConfig;
import software.amazon.awscdk.Acknowledgment;
import software.amazon.awscdk.Stack;
import software.amazon.awscdk.StackProps;
import software.amazon.awscdk.Validations;
import software.amazon.awscdk.aws_apigatewayv2_authorizers.HttpJwtAuthorizer;
import software.amazon.awscdk.aws_apigatewayv2_integrations.HttpServiceDiscoveryIntegration;
import software.amazon.awscdk.services.apigateway.AccessLogFormat;
import software.amazon.awscdk.services.apigatewayv2.HttpApi;
import software.amazon.awscdk.services.apigatewayv2.HttpMethod;
import software.amazon.awscdk.services.apigatewayv2.HttpRoute;
import software.amazon.awscdk.services.apigatewayv2.HttpRouteIntegration;
import software.amazon.awscdk.services.apigatewayv2.HttpRouteKey;
import software.amazon.awscdk.services.apigatewayv2.HttpStage;
import software.amazon.awscdk.services.apigatewayv2.IAccessLogDestination;
import software.amazon.awscdk.services.apigatewayv2.IAccessLogSettings;
import software.amazon.awscdk.services.apigatewayv2.IHttpApi;
import software.amazon.awscdk.services.apigatewayv2.IHttpRouteAuthorizer;
import software.amazon.awscdk.services.apigatewayv2.IVpcLink;
import software.amazon.awscdk.services.apigatewayv2.LogGroupLogDestination;
import software.amazon.awscdk.services.apigatewayv2.MappingValue;
import software.amazon.awscdk.services.apigatewayv2.ParameterMapping;
import software.amazon.awscdk.services.apigatewayv2.VpcLink;
import software.amazon.awscdk.services.ec2.ISecurityGroup;
import software.amazon.awscdk.services.ec2.IVpc;
import software.amazon.awscdk.services.ec2.SubnetSelection;
import software.amazon.awscdk.services.servicediscovery.DnsRecordType;
import software.amazon.awscdk.services.servicediscovery.INamespace;
import software.amazon.awscdk.services.servicediscovery.RoutingPolicy;
import software.amazon.awscdk.services.servicediscovery.Service;
import software.amazon.awscdk.services.servicediscovery.ServiceAttributes;
import software.amazon.awscdk.services.ssm.StringParameter;
import software.constructs.Construct;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Objects;

/**
 * The HTTP API: a JWT authorizer backed by the JWKS issuer, one VPC link, private Cloud Map
 * integrations per service, and JSON access logs on the default stage. Protected routes overwrite
 * X-User-Id from the token; public routes strip it so clients can't spoof it.
 */
public class ApiStack extends Stack {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final HttpApi httpApi;

    public ApiStack(final Construct scope,
                    final String id,
                    final StackProps props,
                    final AppConfig config,
                    final String issuer,
                    final IVpc vpc,
                    final SubnetSelection appSubnets,
                    final ISecurityGroup vpcLinkSecurityGroup,
                    final INamespace namespace) {
        super(scope, id, props);

        var api = config.api();

        this.httpApi = HttpApi.Builder.create(this, api.apiConstructId())
                .apiName(api.apiName())
                .createDefaultStage(false)
                .build();

        // Same construct ID as CDK's own default stage, so the live $default stage updates in place.
        HttpStage.Builder.create(httpApi, api.defaultStageConstructId())
                .httpApi(httpApi)
                .stageName(api.defaultStageName())
                .autoDeploy(true)
                .accessLogSettings(accessLogSettings(
                        new LogGroupLogDestination(StackSupport.logGroup(this, api.accessLogsConstructId(), api.accessLogGroupName(), config)),
                        AccessLogFormat.custom(JSON.writeValueAsString(api.accessLogFields()))))
                .build();

        var vpcLink = VpcLink.Builder.create(this, api.vpcLinkConstructId())
                .vpcLinkName(api.vpcLinkName())
                .vpc(vpc)
                .subnets(appSubnets)
                .securityGroups(List.of(vpcLinkSecurityGroup))
                .build();

        var authorizer = HttpJwtAuthorizer.Builder.create(api.authorizerConstructId(), issuer)
                .authorizerName(api.authorizerName())
                .jwtAudience(List.of(config.auth().audience()))
                .build();

        config.services()
                .forEach(service -> addServiceRoutes(api, service, vpcLink, authorizer, namespace));
    }

    public IHttpApi getHttpApi() {
        return httpApi;
    }

    private void addServiceRoutes(final ApiConfig api,
                                  final ServiceConfig service,
                                  final IVpcLink vpcLink,
                                  final IHttpRouteAuthorizer authorizer,
                                  final INamespace namespace) {
        var routes = service.api();
        var cloudMapService = Service.fromServiceAttributes(this, routes.importedDiscoveryConstructId(),
                ServiceAttributes.builder()
                        .namespace(namespace)
                        .serviceName(service.name())
                        .serviceArn(StringParameter.valueForStringParameter(this, service.discoveryArnParameter().name()))
                        .serviceId(StringParameter.valueForStringParameter(this, service.discoveryIdParameter().name()))
                        .dnsRecordType(DnsRecordType.SRV)
                        .routingPolicy(RoutingPolicy.MULTIVALUE)
                        .build());

        var protectedIntegration = HttpServiceDiscoveryIntegration.Builder
                .create(routes.integrationConstructId(), cloudMapService)
                .vpcLink(vpcLink)
                .parameterMapping(new ParameterMapping()
                        .overwriteHeader(api.userIdHeader(), MappingValue.contextVariable(api.userIdClaimVariable())))
                .build();
        routes.protectedRoutes()
                .forEach(route -> route(route, protectedIntegration)
                        .authorizer(authorizer)
                        .build());

        if (Objects.nonNull(routes.publicIntegrationConstructId())) {
            var publicIntegration = HttpServiceDiscoveryIntegration.Builder
                    .create(routes.publicIntegrationConstructId(), cloudMapService)
                    .vpcLink(vpcLink)
                    .parameterMapping(new ParameterMapping()
                            .removeHeader(api.userIdHeader()))
                    .build();
            routes.publicRoutes()
                    .forEach(route -> acknowledgePublicRoute(route(route, publicIntegration).build()));
        }
    }

    private HttpRoute.Builder route(final RouteConfig route, final HttpRouteIntegration integration) {
        return HttpRoute.Builder.create(this, route.constructId())
                .httpApi(httpApi)
                .routeKey(HttpRouteKey.with(route.path(), HttpMethod.valueOf(route.method())))
                .integration(integration);
    }

    /**
     * IAccessLogSettings has no builder. jsii maps every public method of an implementation onto
     * the interface, so this exposes only the two getters (a record's accessors would clash).
     */
    private static IAccessLogSettings accessLogSettings(final IAccessLogDestination destination,
                                                        final AccessLogFormat format) {
        return new IAccessLogSettings() {
            @Override
            public IAccessLogDestination getDestination() {
                return destination;
            }

            @Override
            public AccessLogFormat getFormat() {
                return format;
            }
        };
    }

    private static void acknowledgePublicRoute(final HttpRoute route) {
        Validations.of(route).acknowledge(Acknowledgment.builder()
                .id("AwsSolutions-APIG4")
                .reason("Login and register are public by requirement; they issue the JWT the other routes require.")
                .build());
    }
}
