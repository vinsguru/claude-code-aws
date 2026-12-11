---
description: ECS Fargate Standards for infra code
paths:
  - "src/**"
  - "environments/**"
  - "cdk.json"
---

# ECS Fargate Standards

## 1. Service Discovery

* **Cloud Map:** Use Cloud Map private DNS for all service-to-service communication.
* **DNS Name:** Name every service `{service-name}.{env}.internal` (e.g. `order-service.dev.internal`).
* **DNS Records:**
  * Register an `A` record for every service. Cloud Map creates records only for the types defined on the service, so an `SRV`-only service doesn't resolve for a plain HTTP client.
  * Also register an `SRV` record when an API Gateway VPC link (Cloud Map) integration targets the service.
  * Never add `SRV` to a service no API Gateway integration targets.
  * Register the container name and `containerPort` on the ECS service whenever it has an `SRV` record.
* **Container Port:** Set `containerPort` (e.g. `8080`) explicitly on the task definition container.
* **Health Propagation:** Set a custom health check with a failure threshold of 1 on every Cloud Map `Service`.

## 2. Container Health Checks

* Register an HTTP health check on every app container.
* Read the path, port, and timings from `environments/{env}/config.json`.
  * Default the path to `/health` and the start period to 90 seconds.

```java
var healthCheck = HealthCheck.builder()
    .command(List.of("CMD-SHELL", String.format("curl -f http://localhost:%d%s || exit 1", health.containerPort(), health.path())))
    .interval(Duration.seconds(health.intervalSeconds()))
    .timeout(Duration.seconds(health.timeoutSeconds()))
    .retries(health.retries())
    .startPeriod(Duration.seconds(health.startPeriodSeconds()))
    .build();
```

## 3. Execution Role and Task Role

* Give every task definition two separate roles:
  * **Execution role (`executionRole`):** pulls images, fetches secrets and parameters, and streams logs.
  * **Task role (`taskRole`):** used only by the running application code.

## 4. Configuration and Secrets

* **App Config Through Secrets:** Bind every application config value through the ECS `secrets` property, sourced from Secrets Manager or SSM Parameter Store.
  * Never hardcode application config in the container's `environment`.
* **Instrumentation Exception:** Set constant instrumentation settings that an observability guide adds (e.g. agent flags, OTLP endpoints) in the container's plain `environment`.

## 5. Deployment and Shutdown

* **Circuit Breaker:** Enable the deployment circuit breaker with rollback on every service.

```java
.circuitBreaker(DeploymentCircuitBreaker.builder().rollback(true).build())
```

* **Minimum Healthy Percent:** Set every `FargateService`'s minimum healthy percent to 100.
* **Graceful Termination:** Set `stopTimeout` (e.g. `Duration.seconds(30)`) on every container definition.

## 6. Compute

* **ARM64:** Default to `CpuArchitecture.ARM64` unless the app has an x86-only native dependency.
* **Explicit Resources:** Set `cpu` and `memoryLimitMiB` at the task level, read from config.
  * Default generated config to `512` CPU and `1024` MiB.

## 7. Container Image

* **Image Contract:** Require the image to listen on `containerPort`, return HTTP 200 on the health check path, and include `curl`.
* **Repository Import:** Import the service's repository with `Repository.fromRepositoryArn(scope, id, repositoryArn)`, reading the ARN from config. Never create it in the service stack.
* **Image Tag Parameter:** Pass the image tag as a CloudFormation parameter, never from config.
  * Create a `CfnParameter` with a stable logical ID read from config (e.g. `OrderImageTag`), type `String`, default `none`.
  * Use `ContainerImage.fromEcrRepository(repository, tag.getValueAsString())`, never `fromRegistry()`.
  * Output the parameter name and the repository URI, so release workflows read them from the stack.
* **First Deploy Without an Image:** Run zero tasks while the image tag is `none`.
* **One Writer:**
  * Never set `desiredCount` on a `FargateService`. Autoscaling owns the running count.
  * Never write the running tag into code or config. The release pipeline owns it.