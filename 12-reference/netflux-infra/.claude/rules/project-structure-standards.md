---
description: Project Structure Standards for infra code
paths:
  - "src/**"
  - "environments/**"
  - "cdk.json"
---

# Project Structure Standards

## Directory Layout

* Keep infra code under `src/`, environment config under `environments/`, and the CDK runner in `cdk.json`.

```text
platform-infra/
├── environments/
│   ├── dev/
│   │   └── config.json
│   └── prod/
│       └── config.json
├── src/
│   ├── main/
│   │   └── java/
│   │       └── com/
│   │           └── platform/
│   │               └── infra/
│   │                   ├── InfraApp.java           # Entry point
│   │                   ├── config/
│   │                   │   ├── AppConfig.java      # Config records
│   │                   │   ├── VpcConfig.java
│   │                   │   └── DatabaseConfig.java
│   │                   └── stacks/
│   │                       ├── NetworkStack.java
│   │                       ├── DatabaseStack.java
│   │                       └── ComputeStack.java
│   └── test/
│       └── java/
│           └── com/
│               └── platform/
│                   └── infra/
│                       └── NetworkStackTest.java   # CDK assertion tests
├── cdk.json
└── pom.xml
```

## Packages

* **Root Package:** Place every class under the project's root package, listed in `CLAUDE.md`.
* **`config` Package:** Hold only Jackson-serializable `record` types.
  * Never add stack logic or AWS CDK imports to it.
* **`stacks` Package:** Hold one `Stack` class per infrastructure capability (e.g. networking, stateful storage, compute).
* **Entry Point:** Place `InfraApp.java` directly in the root package.
  * Read CDK context, load the environment's config, and wire stacks together in it.

## Stack Splitting and Wiring

* **No Monolithic Stacks:** Never build everything in a single stack.
* **Stack IDs From Config:** Pass stack IDs (`config.{domain}().stackId()`) straight from config. Never build them by concatenating strings.

```java
// FORBIDDEN: one giant stack
public class EverythingStack extends Stack {
    public EverythingStack(Construct scope, String id, StackProps props) {
        // VPC, database, ECS, and DNS all in one place
    }
}

// CORRECT: single-responsibility stacks, deployed to the configured account and region
public class InfraApp {
    public static void main(final String[] args) {
        var app = new App();
        var env = (String) app.getNode().tryGetContext("env");
        var config = loadConfig(env);

        var stackProps = StackProps.builder()
                .env(Environment.builder()
                        .account(config.account())
                        .region(config.region())
                        .build())
                .build();

        var networkStack = new NetworkStack(app, config.vpc().stackId(), stackProps, config);
        new DatabaseStack(app, config.database().stackId(), stackProps, config, networkStack.getVpc());

        app.synth();
    }
}
```

## CDK Runner (`cdk.json`)

* **Run From Source:** Invoke `InfraApp` from `cdk.json` through the Exec Maven Plugin or a direct `java -cp` call. Never require a pre-built JAR.

```json
{
  "app": "mvn -e -q compile exec:java -Dexec.mainClass=com.platform.infra.InfraApp",
  "context": {
    "@aws-cdk/core:enablePartitionLiterals": true
  }
}
```
