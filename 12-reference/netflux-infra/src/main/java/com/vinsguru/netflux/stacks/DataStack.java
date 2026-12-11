package com.vinsguru.netflux.stacks;

import com.vinsguru.netflux.config.AppConfig;
import com.vinsguru.netflux.config.DatabaseConfig;
import com.vinsguru.netflux.config.ServiceDatabaseConfig;
import software.amazon.awscdk.Acknowledgment;
import software.amazon.awscdk.CustomResource;
import software.amazon.awscdk.Duration;
import software.amazon.awscdk.RemovalPolicy;
import software.amazon.awscdk.Stack;
import software.amazon.awscdk.StackProps;
import software.amazon.awscdk.Validations;
import software.amazon.awscdk.customresources.Provider;
import software.amazon.awscdk.services.ec2.ISecurityGroup;
import software.amazon.awscdk.services.ec2.IVpc;
import software.amazon.awscdk.services.ec2.InstanceType;
import software.amazon.awscdk.services.ec2.Port;
import software.amazon.awscdk.services.ec2.SecurityGroup;
import software.amazon.awscdk.services.ec2.SubnetSelection;
import software.amazon.awscdk.services.lambda.nodejs.BundlingOptions;
import software.amazon.awscdk.services.lambda.nodejs.NodejsFunction;
import software.amazon.awscdk.services.rds.Credentials;
import software.amazon.awscdk.services.rds.DatabaseInstance;
import software.amazon.awscdk.services.rds.DatabaseInstanceEngine;
import software.amazon.awscdk.services.rds.DatabaseSecret;
import software.amazon.awscdk.services.rds.PostgresEngineVersion;
import software.amazon.awscdk.services.rds.PostgresInstanceEngineProps;
import software.amazon.awscdk.services.rds.StorageType;
import software.amazon.awscdk.services.rds.SubnetGroup;
import software.amazon.awscdk.services.secretsmanager.ISecret;
import software.amazon.awscdk.services.secretsmanager.Secret;
import software.amazon.awscdk.services.secretsmanager.SecretStringGenerator;
import software.amazon.awscdk.services.ssm.StringParameter;
import software.constructs.Construct;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * The shared RDS PostgreSQL instance, its master secret and security group, one secret per
 * database-backed service, and the custom resource that creates each service's database and user.
 */
public class DataStack extends Stack {

    private static final String SETUP_FUNCTION_ENTRY = "src/main/lambda/db-setup/index.js";
    private static final String PG_MODULE = "pg";
    private static final String CA_CERTS_VARIABLE = "NODE_EXTRA_CA_CERTS";
    private static final String PASSWORD_KEY = "password";

    public DataStack(final Construct scope,
                     final String id,
                     final StackProps props,
                     final AppConfig config,
                     final IVpc vpc,
                     final SubnetSelection appSubnets,
                     final Map<String, ISecurityGroup> serviceSecurityGroups) {
        super(scope, id, props);

        var database = config.database();
        var port = Port.tcp(database.port());

        var securityGroup = SecurityGroup.Builder.create(this, database.securityGroupConstructId())
                .vpc(vpc)
                .securityGroupName(database.securityGroupName())
                .description("Shared RDS PostgreSQL instance")
                .allowAllOutbound(true)
                .build();

        var masterSecret = DatabaseSecret.Builder.create(this, database.credentialsSecretConstructId())
                .username(database.masterUsername())
                .secretName(StackSupport.secretName(database.credentialsSecretNamePrefix()))
                .build();
        masterSecret.applyRemovalPolicy(RemovalPolicy.DESTROY);
        acknowledgeNoRotation(masterSecret);

        var instance = createInstance(database, vpc, securityGroup, masterSecret, config);

        database.serviceDatabases()
                .forEach(serviceDatabase -> securityGroup.addIngressRule(
                        serviceSecurityGroups.get(serviceDatabase.component()),
                        port,
                        String.format("%s to RDS", serviceDatabase.component())));

        var serviceSecrets = database.serviceDatabases()
                .stream()
                .collect(Collectors.toUnmodifiableMap(
                        ServiceDatabaseConfig::component,
                        serviceDatabase -> createServiceSecret(serviceDatabase, instance, database)));

        createSetup(database, config, vpc, appSubnets, securityGroup, port, instance, masterSecret, serviceSecrets);
    }

    private DatabaseInstance createInstance(final DatabaseConfig database,
                                            final IVpc vpc,
                                            final ISecurityGroup securityGroup,
                                            final ISecret masterSecret,
                                            final AppConfig config) {
        var dbSubnets = SubnetSelection.builder()
                .subnetGroupName(config.network().dbSubnetName())
                .build();

        var subnetGroup = SubnetGroup.Builder.create(this, database.subnetGroupConstructId())
                .subnetGroupName(database.subnetGroupName())
                .description("Shared RDS PostgreSQL instance subnets")
                .vpc(vpc)
                .vpcSubnets(dbSubnets)
                .removalPolicy(RemovalPolicy.DESTROY)
                .build();

        var instance = DatabaseInstance.Builder.create(this, database.instanceConstructId())
                .instanceIdentifier(database.instanceIdentifier())
                .engine(DatabaseInstanceEngine.postgres(PostgresInstanceEngineProps.builder()
                        .version(PostgresEngineVersion.of(database.engineFullVersion(), database.engineMajorVersion()))
                        .build()))
                .instanceType(new InstanceType(database.instanceType()))
                .vpc(vpc)
                .subnetGroup(subnetGroup)
                .securityGroups(List.of(securityGroup))
                .port(database.port())
                .credentials(Credentials.fromSecret(masterSecret))
                .allocatedStorage(database.allocatedStorageGb())
                .storageType(StorageType.GP3)
                .storageEncrypted(true)
                .multiAz(false)
                .publiclyAccessible(false)
                .backupRetention(Duration.days(0))
                .deleteAutomatedBackups(true)
                .deletionProtection(false)
                .removalPolicy(RemovalPolicy.DESTROY)
                .build();

        var validations = Validations.of(instance);
        List.of(
                Acknowledgment.builder()
                        .id("AwsSolutions-RDS3")
                        .reason("Project constraints require a Single-AZ instance, accepted for cost (ADR 001).")
                        .build(),
                Acknowledgment.builder()
                        .id("AwsSolutions-RDS10")
                        .reason("Lifecycle standards require deletion protection off, so every environment can be destroyed.")
                        .build(),
                Acknowledgment.builder()
                        .id("AwsSolutions-RDS11")
                        .reason("The services' JDBC URLs use the PostgreSQL default port 5432, as the task requires.")
                        .build(),
                Acknowledgment.builder()
                        .id("AwsSolutions-RDS13")
                        .reason("Lifecycle standards require no database backups or snapshots.")
                        .build())
                .forEach(validations::acknowledge);
        return instance;
    }

    private ISecret createServiceSecret(final ServiceDatabaseConfig serviceDatabase,
                                        final DatabaseInstance instance,
                                        final DatabaseConfig database) {
        var jdbcUrl = String.format("jdbc:postgresql://%s:%d/%s",
                instance.getDbInstanceEndpointAddress(), database.port(), serviceDatabase.databaseName());
        // Sorted keys keep the secret template identical on every synth.
        var template = toJsonString(new TreeMap<>(Map.of(
                "username", serviceDatabase.username(),
                "jdbcurl", jdbcUrl)));

        var secret = Secret.Builder.create(this, serviceDatabase.secretConstructId())
                .secretName(StackSupport.secretName(serviceDatabase.secretNamePrefix()))
                .description(String.format("%s database credentials (username, password, jdbcurl)", serviceDatabase.component()))
                .generateSecretString(SecretStringGenerator.builder()
                        .secretStringTemplate(template)
                        .generateStringKey(PASSWORD_KEY)
                        .excludePunctuation(true)
                        .build())
                .removalPolicy(RemovalPolicy.DESTROY)
                .build();
        acknowledgeNoRotation(secret);

        StringParameter.Builder.create(this, serviceDatabase.secretArnParameter().constructId())
                .parameterName(serviceDatabase.secretArnParameter().name())
                .stringValue(secret.getSecretArn())
                .build();
        return secret;
    }

    private void createSetup(final DatabaseConfig database,
                             final AppConfig config,
                             final IVpc vpc,
                             final SubnetSelection appSubnets,
                             final SecurityGroup dbSecurityGroup,
                             final Port port,
                             final DatabaseInstance instance,
                             final ISecret masterSecret,
                             final Map<String, ISecret> serviceSecrets) {
        var setup = database.setup();

        var setupSecurityGroup = SecurityGroup.Builder.create(this, setup.securityGroupConstructId())
                .vpc(vpc)
                .securityGroupName(setup.securityGroupName())
                .description("Database setup custom resource Lambda")
                .allowAllOutbound(true)
                .build();
        dbSecurityGroup.addIngressRule(setupSecurityGroup, port, "Database setup Lambda to RDS");

        var function = NodejsFunction.Builder.create(this, setup.functionConstructId())
                .functionName(setup.functionName())
                .entry(SETUP_FUNCTION_ENTRY)
                .projectRoot(StackSupport.LAMBDA_PROJECT_ROOT)
                .depsLockFilePath(StackSupport.LAMBDA_LOCK_FILE)
                .runtime(StackSupport.runtime(config))
                .timeout(Duration.seconds(setup.timeoutSeconds()))
                .memorySize(setup.memoryMiB())
                .vpc(vpc)
                .vpcSubnets(appSubnets)
                .securityGroups(List.of(setupSecurityGroup))
                .environment(Map.of(CA_CERTS_VARIABLE, database.caCertsPath()))
                .bundling(BundlingOptions.builder()
                        .nodeModules(List.of(PG_MODULE))
                        .build())
                .logGroup(StackSupport.logGroup(this, setup.logsConstructId(), setup.logGroupName(), config))
                .build();
        StackSupport.acknowledgeBasicExecution(function);
        Validations.of(function).acknowledge(Acknowledgment.builder()
                .id("AwsSolutions-IAM4[Policy::arn:<AWS::Partition>:iam::aws:policy/service-role/AWSLambdaVPCAccessExecutionRole]")
                .reason("The AWS managed VPC access policy only grants the network interface actions a VPC Lambda needs.")
                .build());

        masterSecret.grantRead(function);
        serviceSecrets.values()
                .forEach(secret -> secret.grantRead(function));

        var provider = Provider.Builder.create(this, setup.providerConstructId())
                .onEventHandler(function)
                .providerFunctionName(setup.providerFunctionName())
                .logGroup(StackSupport.logGroup(this, setup.providerLogsConstructId(), setup.providerLogGroupName(), config))
                .build();
        StackSupport.acknowledgeProvider(provider, function);

        var databases = database.serviceDatabases()
                .stream()
                .map(serviceDatabase -> Map.of(
                        "DatabaseName", serviceDatabase.databaseName(),
                        "SecretArn", serviceSecrets.get(serviceDatabase.component()).getSecretArn()))
                .toList();

        var resource = CustomResource.Builder.create(this, setup.resourceConstructId())
                .serviceToken(provider.getServiceToken())
                .properties(Map.of(
                        "MasterSecretArn", masterSecret.getSecretArn(),
                        "Host", instance.getDbInstanceEndpointAddress(),
                        "Port", String.valueOf(database.port()),
                        "MaintenanceDatabase", database.maintenanceDatabase(),
                        "Databases", databases))
                .build();
        resource.getNode().addDependency(instance);
    }

    private static void acknowledgeNoRotation(final ISecret secret) {
        Validations.of(secret).acknowledge(Acknowledgment.builder()
                .id("AwsSolutions-SMG4")
                .reason("Credential rotation is out of scope (ADR 001); the database setup sets each password once from its secret.")
                .build());
    }
}
