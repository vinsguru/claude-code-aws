package com.vinsguru.netflux.stacks;

import com.vinsguru.netflux.config.AppConfig;
import com.vinsguru.netflux.config.EnvironmentSecretConfig;
import com.vinsguru.netflux.config.GithubConfig;
import com.vinsguru.netflux.config.ParameterConfig;
import com.vinsguru.netflux.config.ParameterImportConfig;
import com.vinsguru.netflux.config.SecretImportConfig;
import com.vinsguru.netflux.config.ServiceConfig;
import software.amazon.awscdk.Acknowledgment;
import software.amazon.awscdk.Annotations;
import software.amazon.awscdk.Aws;
import software.amazon.awscdk.CfnCondition;
import software.amazon.awscdk.CfnOutput;
import software.amazon.awscdk.CfnParameter;
import software.amazon.awscdk.Duration;
import software.amazon.awscdk.Fn;
import software.amazon.awscdk.Stack;
import software.amazon.awscdk.StackProps;
import software.amazon.awscdk.Validations;
import software.amazon.awscdk.services.applicationautoscaling.CfnScalableTarget;
import software.amazon.awscdk.services.applicationautoscaling.EnableScalingProps;
import software.amazon.awscdk.services.cloudwatch.Dashboard;
import software.amazon.awscdk.services.cloudwatch.Stats;
import software.amazon.awscdk.services.ec2.ISubnet;
import software.amazon.awscdk.services.ec2.SecurityGroup;
import software.amazon.awscdk.services.ec2.SecurityGroupImportOptions;
import software.amazon.awscdk.services.ec2.Subnet;
import software.amazon.awscdk.services.ec2.SubnetSelection;
import software.amazon.awscdk.services.ec2.Vpc;
import software.amazon.awscdk.services.ec2.VpcAttributes;
import software.amazon.awscdk.services.ecr.IRepository;
import software.amazon.awscdk.services.ecr.Repository;
import software.amazon.awscdk.services.ecs.AssociateCloudMapServiceOptions;
import software.amazon.awscdk.services.ecs.AwsLogDriverProps;
import software.amazon.awscdk.services.ecs.CfnService;
import software.amazon.awscdk.services.ecs.Cluster;
import software.amazon.awscdk.services.ecs.ClusterAttributes;
import software.amazon.awscdk.services.ecs.ContainerDefinition;
import software.amazon.awscdk.services.ecs.ContainerDefinitionOptions;
import software.amazon.awscdk.services.ecs.ContainerDependency;
import software.amazon.awscdk.services.ecs.ContainerDependencyCondition;
import software.amazon.awscdk.services.ecs.ContainerImage;
import software.amazon.awscdk.services.ecs.CpuArchitecture;
import software.amazon.awscdk.services.ecs.CpuUtilizationScalingProps;
import software.amazon.awscdk.services.ecs.DeploymentCircuitBreaker;
import software.amazon.awscdk.services.ecs.FargateService;
import software.amazon.awscdk.services.ecs.FargateTaskDefinition;
import software.amazon.awscdk.services.ecs.HealthCheck;
import software.amazon.awscdk.services.ecs.LogDriver;
import software.amazon.awscdk.services.ecs.MountPoint;
import software.amazon.awscdk.services.ecs.OperatingSystemFamily;
import software.amazon.awscdk.services.ecs.PortMapping;
import software.amazon.awscdk.services.ecs.RuntimePlatform;
import software.amazon.awscdk.services.ecs.Secret;
import software.amazon.awscdk.services.ecs.Volume;
import software.amazon.awscdk.services.iam.Effect;
import software.amazon.awscdk.services.iam.IRole;
import software.amazon.awscdk.services.iam.ManagedPolicy;
import software.amazon.awscdk.services.iam.PolicyStatement;
import software.amazon.awscdk.services.iam.Role;
import software.amazon.awscdk.services.iam.ServicePrincipal;
import software.amazon.awscdk.services.iam.WebIdentityPrincipal;
import software.amazon.awscdk.services.logs.ILogGroup;
import software.amazon.awscdk.services.secretsmanager.ISecret;
import software.amazon.awscdk.services.servicediscovery.DnsRecordType;
import software.amazon.awscdk.services.servicediscovery.HealthCheckCustomConfig;
import software.amazon.awscdk.services.servicediscovery.IPrivateDnsNamespace;
import software.amazon.awscdk.services.servicediscovery.PrivateDnsNamespace;
import software.amazon.awscdk.services.servicediscovery.PrivateDnsNamespaceAttributes;
import software.amazon.awscdk.services.servicediscovery.Service;
import software.amazon.awscdk.services.ssm.IStringParameter;
import software.amazon.awscdk.services.ssm.StringParameter;
import software.constructs.Construct;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * One backend service: its Fargate task and service, Cloud Map A and SRV records, autoscaling,
 * log groups, Application Signals instrumentation, dashboard, and release role. Every platform
 * value is read from SSM.
 */
public class ServiceStack extends Stack {

    private static final String ECS_TASKS_PRINCIPAL = "ecs-tasks.amazonaws.com";
    private static final String GITHUB_OIDC_HOST = "token.actions.githubusercontent.com";
    private static final int CLOUD_MAP_FAILURE_THRESHOLD = 1;
    private static final int NO_TASKS = 0;
    private static final int MINIMUM_HEALTHY_PERCENT = 100;
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String HEALTH_DROP_RULE = "drop-health-checks";
    private static final String HEALTH_OPERATION = "GET %s";
    private static final String RESOURCE_ATTRIBUTES = "service.name=%s,deployment.environment=%s";
    private static final String OPERATION_LABEL = "${PROP('Dim.Operation')}";
    private static final String DEPENDENCY_LABEL = "${PROP('Dim.RemoteService')} ${PROP('Dim.RemoteOperation')}";

    private final List<String> readParameterNames = new ArrayList<>();

    public ServiceStack(final Construct scope,
                        final String id,
                        final StackProps props,
                        final AppConfig config,
                        final ServiceConfig service) {
        super(scope, id, props);

        var network = config.network();
        var compute = config.compute();

        var vpc = Vpc.fromVpcAttributes(this, service.importedVpcConstructId(), VpcAttributes.builder()
                .vpcId(read(network.vpcIdParameter()))
                .availabilityZones(network.availabilityZones())
                .build());

        var subnets = IntStream.range(0, network.appSubnetIdParameters().size())
                .mapToObj(index -> importSubnet(service.importedSubnetConstructIds().get(index),
                        network.appSubnetIdParameters().get(index)))
                .toList();

        var cluster = Cluster.fromClusterAttributes(this, service.importedClusterConstructId(), ClusterAttributes.builder()
                .clusterName(read(compute.clusterNameParameter()))
                .clusterArn(read(compute.clusterArnParameter()))
                .vpc(vpc)
                .build());

        var namespace = PrivateDnsNamespace.fromPrivateDnsNamespaceAttributes(this,
                service.importedNamespaceConstructId(),
                PrivateDnsNamespaceAttributes.builder()
                        .namespaceId(read(compute.namespaceIdParameter()))
                        .namespaceArn(read(compute.namespaceArnParameter()))
                        .namespaceName(read(compute.namespaceNameParameter()))
                        .build());

        var securityGroup = SecurityGroup.fromSecurityGroupId(this,
                service.importedSecurityGroupConstructId(),
                read(service.securityGroupIdParameter()),
                SecurityGroupImportOptions.builder()
                        .mutable(false)
                        .build());

        var repository = Repository.fromRepositoryArn(this, service.importedRepositoryConstructId(), service.repositoryArn());

        var imageTag = CfnParameter.Builder.create(this, service.imageTagParameterId())
                .type("String")
                .defaultValue(service.imageTagNone())
                .description(String.format("Image tag of %s, set by its release workflow", service.name()))
                .build();

        var noImage = CfnCondition.Builder.create(this, service.conditionConstructId())
                .expression(Fn.conditionEquals(imageTag.getValueAsString(), service.imageTagNone()))
                .build();

        var executionRole = role(service.executionRoleConstructId(), service.executionRoleName());
        var taskRole = role(service.taskRoleConstructId(), service.taskRoleName());

        var taskDefinition = FargateTaskDefinition.Builder.create(this, service.taskConstructId())
                .family(service.taskFamily())
                .cpu(service.cpu())
                .memoryLimitMiB(service.memoryMiB())
                .runtimePlatform(RuntimePlatform.builder()
                        .cpuArchitecture(CpuArchitecture.ARM64)
                        .operatingSystemFamily(OperatingSystemFamily.LINUX)
                        .build())
                .executionRole(executionRole)
                .taskRole(taskRole)
                .build();

        var instrumentation = config.observability().instrumentation();
        taskDefinition.addVolume(Volume.builder()
                .name(instrumentation.volumeName())
                .build());

        var logGroup = StackSupport.logGroup(this, service.logsConstructId(), service.logGroupName(), config);
        var init = addInitContainer(config, service, taskDefinition, logGroup);
        var agent = addAgentContainer(config, service, taskDefinition);

        var container = taskDefinition.addContainer(service.containerConstructId(), ContainerDefinitionOptions.builder()
                .containerName(service.containerName())
                .image(ContainerImage.fromEcrRepository(repository, imageTag.getValueAsString()))
                .portMappings(List.of(PortMapping.builder()
                        .containerPort(service.containerPort())
                        .build()))
                .healthCheck(healthCheck(service))
                .logging(LogDriver.awsLogs(AwsLogDriverProps.builder()
                        .logGroup(logGroup)
                        .streamPrefix(service.logStreamPrefix())
                        .build()))
                .secrets(secrets(service))
                .environment(instrumentationEnvironment(config, service))
                .stopTimeout(Duration.seconds(service.stopTimeoutSeconds()))
                .build());
        container.addMountPoints(instrumentationMount(config));
        container.addContainerDependencies(
                ContainerDependency.builder()
                        .container(init)
                        .condition(ContainerDependencyCondition.SUCCESS)
                        .build(),
                ContainerDependency.builder()
                        .container(agent)
                        .condition(ContainerDependencyCondition.START)
                        .build());

        Validations.of(taskDefinition).acknowledge(Acknowledgment.builder()
                .id("AwsSolutions-ECS2")
                .reason("Only constant instrumentation settings (ADOT agent flags, OTLP endpoints, CloudWatch agent config) are plain environment variables, per the ECS instrumentation exception; app config comes from secrets.")
                .build());

        taskRole.addManagedPolicy(ManagedPolicy.fromAwsManagedPolicyName(instrumentation.agentManagedPolicy()));
        Validations.of(taskRole).acknowledge(Acknowledgment.builder()
                .id(String.format("AwsSolutions-IAM4[Policy::arn:<AWS::Partition>:iam::aws:policy/%s]", instrumentation.agentManagedPolicy()))
                .reason("Application Signals' ECS setup requires this AWS managed policy on the task role, for the CloudWatch agent sidecar to publish metrics, send X-Ray segments, and read sampling rules.")
                .build());

        var fargateService = FargateService.Builder.create(this, service.serviceConstructId())
                .serviceName(service.serviceName())
                .cluster(cluster)
                .taskDefinition(taskDefinition)
                .securityGroups(List.of(securityGroup))
                .vpcSubnets(SubnetSelection.builder()
                        .subnets(subnets)
                        .build())
                .assignPublicIp(false)
                .minHealthyPercent(MINIMUM_HEALTHY_PERCENT)
                .circuitBreaker(DeploymentCircuitBreaker.builder()
                        .rollback(true)
                        .build())
                .build();

        registerCloudMap(service, namespace, fargateService, container);

        var scaling = fargateService.autoScaleTaskCount(EnableScalingProps.builder()
                .minCapacity(service.scaling().minCapacity())
                .maxCapacity(service.scaling().maxCapacity())
                .build());
        scaling.scaleOnCpuUtilization(service.scaling().policyConstructId(), CpuUtilizationScalingProps.builder()
                .targetUtilizationPercent(service.scaling().cpuTargetPercent())
                .build());

        startWithoutTasksUntilReleased(service, noImage, fargateService);

        createDashboard(config, service);

        acknowledgeExecutionRole(executionRole);
        createReleaseRole(config, service, repository);

        Validations.of(this).acknowledge(Acknowledgment.builder()
                .id("CloudFormation-Validate::W2001")
                .reason("The imported VPC needs an ID for the cluster import, but CDK never references it because the service's subnets are explicit.")
                .build());

        CfnOutput.Builder.create(this, service.imageTagOutputId())
                .value(imageTag.getLogicalId())
                .description("CloudFormation parameter that holds the running image tag")
                .build();
        CfnOutput.Builder.create(this, service.repositoryUriOutputId())
                .value(repository.getRepositoryUri())
                .description("ECR repository the release workflow pushes to")
                .build();
    }

    private String read(final ParameterConfig parameter) {
        return read(parameter.name());
    }

    private String read(final String parameterName) {
        readParameterNames.add(parameterName);
        return StringParameter.valueForStringParameter(this, parameterName);
    }

    private ISubnet importSubnet(final String constructId, final ParameterConfig subnetIdParameter) {
        var subnet = Subnet.fromSubnetId(this, constructId, read(subnetIdParameter));
        Annotations.of(subnet).acknowledgeWarning("@aws-cdk/aws-ec2:noSubnetRouteTableId",
                "The service only places tasks in this subnet; nothing reads its route table, which the NAT stack owns.");
        return subnet;
    }

    private IRole role(final String constructId, final String roleName) {
        return Role.Builder.create(this, constructId)
                .roleName(roleName)
                .assumedBy(new ServicePrincipal(ECS_TASKS_PRINCIPAL))
                .build();
    }

    private static HealthCheck healthCheck(final ServiceConfig service) {
        var health = service.health();
        return HealthCheck.builder()
                .command(List.of("CMD-SHELL", String.format("curl -f http://localhost:%d%s || exit 1",
                        service.containerPort(), health.path())))
                .interval(Duration.seconds(health.intervalSeconds()))
                .timeout(Duration.seconds(health.timeoutSeconds()))
                .retries(health.retries())
                .startPeriod(Duration.seconds(health.startPeriodSeconds()))
                .build();
    }

    private ContainerDefinition addInitContainer(final AppConfig config,
                                                 final ServiceConfig service,
                                                 final FargateTaskDefinition taskDefinition,
                                                 final ILogGroup logGroup) {
        var instrumentation = config.observability().instrumentation();
        var init = taskDefinition.addContainer(service.initContainerConstructId(), ContainerDefinitionOptions.builder()
                .containerName(instrumentation.initContainerName())
                .image(ContainerImage.fromRegistry(instrumentation.initImage()))
                .essential(false)
                .command(instrumentation.initCommand())
                .logging(LogDriver.awsLogs(AwsLogDriverProps.builder()
                        .logGroup(logGroup)
                        .streamPrefix(instrumentation.initLogStreamPrefix())
                        .build()))
                .stopTimeout(Duration.seconds(service.stopTimeoutSeconds()))
                .build());
        init.addMountPoints(instrumentationMount(config));
        return init;
    }

    private ContainerDefinition addAgentContainer(final AppConfig config,
                                                  final ServiceConfig service,
                                                  final FargateTaskDefinition taskDefinition) {
        var instrumentation = config.observability().instrumentation();
        return taskDefinition.addContainer(service.agentContainerConstructId(), ContainerDefinitionOptions.builder()
                .containerName(instrumentation.agentContainerName())
                .image(ContainerImage.fromRegistry(instrumentation.agentImage()))
                .essential(false)
                .environment(Map.of(instrumentation.agentConfigVariable(), agentConfig(service)))
                .logging(LogDriver.awsLogs(AwsLogDriverProps.builder()
                        .logGroup(StackSupport.logGroup(this, service.agentLogsConstructId(), service.agentLogGroupName(), config))
                        .streamPrefix(service.agentLogStreamPrefix())
                        .build()))
                .stopTimeout(Duration.seconds(service.stopTimeoutSeconds()))
                .build());
    }

    /**
     * CloudWatch agent config: receive Application Signals metrics and traces, and drop the health
     * check operation from both.
     */
    private static String agentConfig(final ServiceConfig service) {
        var dropHealthChecks = Map.of(
                "rule_name", HEALTH_DROP_RULE,
                "selectors", List.of(Map.of(
                        "dimension", Dashboards.OPERATION_DIMENSION,
                        "match", String.format(HEALTH_OPERATION, service.health().path()))),
                "action", "drop");
        var agentConfig = Map.of(
                "logs", Map.of("metrics_collected", Map.of("application_signals", Map.of(
                        "rules", List.of(dropHealthChecks)))),
                "traces", Map.of("traces_collected", Map.of("application_signals", Map.of())));
        return JSON.writeValueAsString(agentConfig);
    }

    private static Map<String, String> instrumentationEnvironment(final AppConfig config, final ServiceConfig service) {
        var instrumentation = config.observability().instrumentation();
        var environment = new LinkedHashMap<>(instrumentation.environment());
        environment.put(instrumentation.resourceAttributesVariable(),
                String.format(RESOURCE_ATTRIBUTES, service.name(), config.environment()));
        return environment;
    }

    private static MountPoint instrumentationMount(final AppConfig config) {
        var instrumentation = config.observability().instrumentation();
        return MountPoint.builder()
                .sourceVolume(instrumentation.volumeName())
                .containerPath(instrumentation.mountPath())
                .readOnly(false)
                .build();
    }

    private void createDashboard(final AppConfig config, final ServiceConfig service) {
        var operation = List.of(Dashboards.OPERATION_DIMENSION);
        var dependency = List.of(Dashboards.REMOTE_OPERATION_DIMENSION, Dashboards.REMOTE_SERVICE_DIMENSION);

        var dashboard = Dashboard.Builder.create(this, service.dashboardConstructId())
                .dashboardName(service.dashboardName())
                .build();

        dashboard.addWidgets(Dashboards.links(String.format("[Back to the overview dashboard](%s)",
                Dashboards.dashboardUrl(config, config.observability().overviewDashboardName()))));

        dashboard.addWidgets(
                Dashboards.graph("Requests per operation", Dashboards.COUNT, List.of(Dashboards.search(
                        config, service, operation, Dashboards.LATENCY, Stats.SAMPLE_COUNT, false, OPERATION_LABEL))),
                Dashboards.graph("p99 latency per operation", Dashboards.MILLISECONDS, List.of(Dashboards.search(
                        config, service, operation, Dashboards.LATENCY, Dashboards.P99, false, OPERATION_LABEL))),
                Dashboards.graph("Fault rate (5xx) per operation", Dashboards.PERCENT, List.of(Dashboards.search(
                        config, service, operation, Dashboards.FAULT, Stats.AVERAGE, true, OPERATION_LABEL))),
                Dashboards.graph("Error rate (4xx) per operation", Dashboards.PERCENT, List.of(Dashboards.search(
                        config, service, operation, Dashboards.ERROR, Stats.AVERAGE, true, OPERATION_LABEL))));

        dashboard.addWidgets(
                Dashboards.graph("Requests per dependency", Dashboards.COUNT, List.of(Dashboards.search(
                        config, service, dependency, Dashboards.LATENCY, Stats.SAMPLE_COUNT, false, DEPENDENCY_LABEL))),
                Dashboards.graph("p99 latency per dependency", Dashboards.MILLISECONDS, List.of(Dashboards.search(
                        config, service, dependency, Dashboards.LATENCY, Dashboards.P99, false, DEPENDENCY_LABEL))),
                Dashboards.graph("Fault rate (5xx) per dependency", Dashboards.PERCENT, List.of(Dashboards.search(
                        config, service, dependency, Dashboards.FAULT, Stats.AVERAGE, true, DEPENDENCY_LABEL))),
                Dashboards.graph("Error rate (4xx) per dependency", Dashboards.PERCENT, List.of(Dashboards.search(
                        config, service, dependency, Dashboards.ERROR, Stats.AVERAGE, true, DEPENDENCY_LABEL))));

        dashboard.addWidgets(
                Dashboards.graph("JVM memory", Dashboards.BYTES, List.of(
                        Dashboards.serviceMetric(config, service, Dashboards.JVM_HEAP_USED, Stats.AVERAGE, "Heap used"),
                        Dashboards.serviceMetric(config, service, Dashboards.JVM_NON_HEAP_USED, Stats.AVERAGE, "Non-heap used"))),
                Dashboards.graph("JVM GC duration", Dashboards.MILLISECONDS, List.of(
                        Dashboards.serviceMetric(config, service, Dashboards.JVM_GC_DURATION, Stats.SUM, "GC duration"))),
                Dashboards.graph("JVM GC count", Dashboards.COUNT, List.of(
                        Dashboards.serviceMetric(config, service, Dashboards.JVM_GC_COUNT, Stats.SUM, "GC count"))),
                Dashboards.graph("JVM threads", Dashboards.COUNT, List.of(
                        Dashboards.serviceMetric(config, service, Dashboards.JVM_THREAD_COUNT, Stats.AVERAGE, "Threads"))));

        dashboard.addWidgets(
                Dashboards.graph("CPU", Dashboards.PERCENT, List.of(
                        Dashboards.ecsMetric(config, service, Dashboards.CPU_UTILIZATION, service.name()))),
                Dashboards.graph("Memory", Dashboards.PERCENT, List.of(
                        Dashboards.ecsMetric(config, service, Dashboards.MEMORY_UTILIZATION, service.name()))));
    }

    private Map<String, Secret> secrets(final ServiceConfig service) {
        var importedSecrets = service.secretImports()
                .stream()
                .collect(Collectors.toUnmodifiableMap(
                        SecretImportConfig::constructId,
                        secretImport -> (ISecret) software.amazon.awscdk.services.secretsmanager.Secret.fromSecretCompleteArn(
                                this, secretImport.constructId(), read(secretImport.arnParameter()))));

        var importedParameters = service.parameterImports()
                .stream()
                .collect(Collectors.toUnmodifiableMap(
                        ParameterImportConfig::constructId,
                        parameterImport -> StringParameter.fromStringParameterName(
                                this, parameterImport.constructId(), parameterImport.name())));

        // Keep config order, so the task definition is identical on every synth.
        return service.environmentSecrets()
                .stream()
                .collect(Collectors.toMap(
                        EnvironmentSecretConfig::variable,
                        secret -> containerSecret(secret, importedSecrets, importedParameters),
                        (first, second) -> first,
                        LinkedHashMap::new));
    }

    private static Secret containerSecret(final EnvironmentSecretConfig secret,
                                          final Map<String, ISecret> importedSecrets,
                                          final Map<String, IStringParameter> importedParameters) {
        if (Objects.nonNull(secret.secretImport())) {
            return Secret.fromSecretsManager(importedSecrets.get(secret.secretImport()), secret.field());
        }
        return Secret.fromSsmParameter(importedParameters.get(secret.parameterImport()));
    }

    private void registerCloudMap(final ServiceConfig service,
                                  final IPrivateDnsNamespace namespace,
                                  final FargateService fargateService,
                                  final ContainerDefinition container) {
        var cloudMapService = Service.Builder.create(this, service.discoveryConstructId())
                .namespace(namespace)
                .name(service.name())
                .dnsRecordType(DnsRecordType.SRV)
                .dnsTtl(Duration.seconds(service.dnsTtlSeconds()))
                .customHealthCheck(HealthCheckCustomConfig.builder()
                        .failureThreshold(CLOUD_MAP_FAILURE_THRESHOLD)
                        .build())
                .build();

        // SRV for the API Gateway integration, A for recommendation-service's plain HTTP calls.
        var cfnCloudMapService = (software.amazon.awscdk.services.servicediscovery.CfnService)
                cloudMapService.getNode().getDefaultChild();
        Objects.requireNonNull(cfnCloudMapService).addPropertyOverride("DnsConfig.DnsRecords", Stream.of(DnsRecordType.SRV, DnsRecordType.A)
                .map(type -> Map.<String, Object>of(
                        "Type", type.toString(),
                        "TTL", service.dnsTtlSeconds()))
                .toList());

        fargateService.associateCloudMapService(AssociateCloudMapServiceOptions.builder()
                .service(cloudMapService)
                .container(container)
                .containerPort(service.containerPort())
                .build());

        StackSupport.publish(this, service.discoveryArnParameter(), cloudMapService.getServiceArn());
        StackSupport.publish(this, service.discoveryIdParameter(), cloudMapService.getServiceId());
    }

    private void startWithoutTasksUntilReleased(final ServiceConfig service,
                                                final CfnCondition noImage,
                                                final FargateService fargateService) {
        var cfnService = (CfnService) Objects.requireNonNull(fargateService.getNode().getDefaultChild());
        cfnService.addPropertyOverride("DesiredCount",
                Fn.conditionIf(noImage.getLogicalId(), NO_TASKS, Aws.NO_VALUE));

        var scalableTarget = (CfnScalableTarget) Objects.requireNonNull(fargateService.getNode()
                .findChild("TaskCount")
                .getNode()
                .findChild("Target")
                .getNode()
                .getDefaultChild());
        scalableTarget.addPropertyOverride("MinCapacity",
                Fn.conditionIf(noImage.getLogicalId(), NO_TASKS, service.scaling().minCapacity()));
    }

    private void createReleaseRole(final AppConfig config, final ServiceConfig service, final IRepository repository) {
        var github = config.github();
        var releaseRole = Role.Builder.create(this, service.releaseRoleConstructId())
                .roleName(service.releaseRoleName())
                .assumedBy(githubPrincipal(github))
                .description(String.format("Release role for %s, assumed by the app repo's %s workflow", service.name(), config.environment()))
                .build();

        releaseRole.addToPolicy(PolicyStatement.Builder.create()
                .effect(Effect.ALLOW)
                .actions(List.of("cloudformation:UpdateStack", "cloudformation:DescribeStacks"))
                .resources(List.of(getStackId()))
                .build());

        repository.grantPullPush(releaseRole);
        releaseRole.addToPolicy(PolicyStatement.Builder.create()
                .effect(Effect.ALLOW)
                .actions(List.of("ecr:DescribeImages"))
                .resources(List.of(repository.getRepositoryArn()))
                .build());

        var parameterArns = Stream.concat(readParameterNames.stream(), Stream.of(config.bootstrapVersionParameter()))
                .distinct()
                .map(name -> String.format("arn:%s:ssm:%s:%s:parameter%s", Aws.PARTITION, getRegion(), getAccount(), name))
                .toList();
        releaseRole.addToPolicy(PolicyStatement.Builder.create()
                .effect(Effect.ALLOW)
                .actions(List.of("ssm:GetParameters"))
                .resources(parameterArns)
                .build());

        Validations.of(releaseRole).acknowledge(Acknowledgment.builder()
                .id("AwsSolutions-IAM5[Resource::*]")
                .reason("ecr:GetAuthorizationToken has no resource-level permissions; every other action is scoped to this stack, repository, and parameters.")
                .build());
    }

    static WebIdentityPrincipal githubPrincipal(final GithubConfig github) {
        return new WebIdentityPrincipal(github.oidcProviderArn(), Map.of(
                "StringEquals", Map.of(
                        String.format("%s:aud", GITHUB_OIDC_HOST), github.oidcAudience(),
                        String.format("%s:sub", GITHUB_OIDC_HOST), github.oidcSubject())));
    }

    private static void acknowledgeExecutionRole(final IRole executionRole) {
        Validations.of(executionRole).acknowledge(Acknowledgment.builder()
                .id("AwsSolutions-IAM5[Resource::*]")
                .reason("ecr:GetAuthorizationToken has no resource-level permissions; image, secret, and log actions are scoped by CDK.")
                .build());
    }
}
