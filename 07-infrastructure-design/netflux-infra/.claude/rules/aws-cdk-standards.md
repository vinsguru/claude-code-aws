---
description: AWS CDK Standards for infra code
paths:
  - "src/**"
  - "environments/**"
  - "cdk.json"
---

# AWS CDK Standards

## Construct Levels

* **L2 and L3 Only:** Use Level 2 or Level 3 (pattern) constructs.
* **Prefer L3 Patterns:** Use curated pattern constructs (e.g. `aws-ecs-patterns`) for common infrastructure combinations.
* **No L1 Constructs:** Never instantiate raw CloudFormation `Cfn*` constructs unless an L2 construct is missing the feature.
* **Fluent Builders:** Use `.Builder.create(scope, constructId)...build()` for every instantiation.

```java
// FORBIDDEN: L1 construct
var vpc = CfnVPC.Builder.create(this, "MyVPC")
        .cidrBlock("10.0.0.0/16")
        .build();

// CORRECT: L2 construct, configured from config
var vpc = Vpc.Builder.create(this, config.vpc().constructId())
        .ipAddresses(IpAddresses.cidr(config.vpc().cidr()))
        .maxAzs(config.vpc().maxAzs())
        .build();
```

## External Configuration

* **Zero Hardcoding:** Never hardcode construct IDs, CIDRs, environment names, capacity counts, or port numbers in a stack.
* **No Derived Identifiers:** Never build an application-facing value by transforming a string in code (e.g. case conversion, suffix stripping, replacing, pluralizing).
  * Applies to physical names, secret names, parameter names, environment variable keys, and paths.
  * Add an explicit field to `environments/{env}/config.json` and read it directly.
* **One Config File per Environment:** Put configuration in `environments/{env}/config.json`.
* **Target Account and Region:** Set `account` and `region` in every environment's config.
  * Deploy every stack to them through `StackProps.env`.
* **Pure Records:** Decode configuration into Java `record` types, with no I/O or parsing logic inside the record.
* **Parse at the Entry Point:** Parse the config file in `InfraApp.java`, and pass typed objects into stack constructors.

### Config Example (`environments/dev/config.json`)

```json
{
  "environment": "dev",
  "account": "111111111111",
  "region": "us-east-1",
  "vpc": {
    "stackId": "NetworkDev",
    "constructId": "ShopVpc",
    "cidr": "10.0.0.0/16",
    "maxAzs": 2
  },
  "database": {
    "stackId": "DataDev",
    "instanceConstructId": "ShopDb",
    "credentialsSecretConstructId": "ShopDbCred",
    "securityGroupConstructId": "ShopDbSg",
    "allocatedStorageGb": 20,
    "port": 5432
  }
}
```

### Config Records

```java
public record VpcConfig(String stackId,
                        String constructId,
                        String cidr,
                        int maxAzs) {
}

public record DatabaseConfig(String stackId,
                             String instanceConstructId,
                             String credentialsSecretConstructId,
                             String securityGroupConstructId,
                             int allocatedStorageGb,
                             int port) {
}

public record AppConfig(String environment,
                        String account,
                        String region,
                        VpcConfig vpc,
                        DatabaseConfig database) {
}
```

### Loading Config

```java
// FORBIDDEN: hardcoded construct ID and capacity
var cluster = DatabaseCluster.Builder.create(this, "PostgresDatabaseCluster")
        .allocatedStorage(100)
        .build();

// CORRECT: config loaded once in InfraApp
private static AppConfig loadConfig(String env) {
    var mapper = JsonMapper.builder().build();
    var configFile = new File(String.format("environments/%s/config.json", env));
    try {
        return mapper.readValue(configFile, AppConfig.class);
    } catch (JacksonException e) {
        throw new RuntimeException(String.format("Failed to parse config file: %s", configFile.getPath()), e);
    }
}
```

## Stack Scopes

* Split stacks by lifecycle:
  * **Shared:** Build them only when the `env` context is `shared`.
    * Resources every environment uses (e.g. ECR repositories).
    * Resources that exist once per account and region (e.g. Application Signals discovery, X-Ray sampling rules, fixed-name log groups).
  * **Per environment:** platform stacks and service stacks. Build them only for a real environment.
* Deploy the shared stacks once, to the same account and region as `dev`.
* Never create a shared resource in an environment stack.

## Stack Per Service

* Give every deployable service (e.g. each backend service) its own stack, holding its compute, scaling, and service discovery.
* Never put two services in one stack, so two releases never update the same stack.
* Keep shared infrastructure (network, database, cluster, gateway) in platform stacks.

## Passing References Between Stacks

* **Typed References:** Pass construct interfaces (e.g. `IVpc`, `IBucket`, `ISecurityGroup`) between platform stacks of the same environment through stack constructors.
* **No String References:** Never bind platform stacks of the same environment with ARNs or physical names as strings.
* **Shared Resources:** Import a shared resource by the ARN in config.
* **Service Stacks Read SSM:** Publish every platform value a service stack needs as an SSM parameter in the platform stack.
  * Read it in the service stack with `StringParameter.valueForStringParameter`, and import the resource with its `from*Attributes` method.
  * Never pass constructs from a platform stack into a service stack. The cross-stack export would lock the platform resource.
  * Make the service stack depend on every platform stack it reads from.

## Security Checks

* Apply cdk-nag's `AwsSolutionsChecks` to the whole app in `InfraApp.java`, using the API of the project's cdk-nag version.
* Acknowledge a finding only on the specific resource, with a written reason. Never acknowledge a rule app-wide.

```java
// FORBIDDEN: hardcoded physical ID
var vpc = Vpc.fromLookup(this, "ImportVpc", VpcLookupOptions.builder().vpcId("vpc-0123456789abcdef0").build());

// CORRECT: typed constructs injected through the constructor
public class AppServiceStack extends Stack {
    public AppServiceStack(final Construct scope,
                           final String id,
                           final StackProps props,
                           final IVpc vpc,
                           final IBucket assetsBucket) {
        super(scope, id, props);
    }
}
```
