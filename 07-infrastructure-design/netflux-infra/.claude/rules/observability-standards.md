---
description: Observability Standards for infra code
paths:
  - "src/**"
  - "environments/**"
  - "cdk.json"
---

# Observability Standards

## Coverage

Applies to every app that requires observability.

* Add observability only to:
  * Backend services.
  * API Gateway and RDS, when requested.
* Never add it to one-time deploy setup (e.g. custom-resource Lambdas), unless explicitly requested.
* Collect traces and metrics from every backend service with Application Signals.
* Source container CPU and memory from the free `AWS/ECS` service metrics.
* Never turn on Container Insights.

## Logs and Retention

Applies to every CloudWatch log group created for compute.

* **Log Driver:** Use the `awslogs` driver on every container, with an explicitly defined log group.
* **Retention:** Never leave a log group with `INFINITE` retention.
  * `dev`: 7 to 14 days.
  * `staging` and `prod`: 30 to 90 days.

## Application Signals

* Create exactly one `AWS::ApplicationSignals::Discovery` per account when any backend service has observability.

## Health Checks

* Keep health checks out of Application Signals metrics and X-Ray traces.

## Trace Sampling

* Trace 100% of requests with X-Ray sampling rules.
  * Do not include background work that isn't part of a request (e.g. connection pool checks).

## Dashboards

* Build one overview dashboard.
  * Show one graph per metric, with one line per backend service:
    * **Fargate service:**
      * Show request count, p99 latency, fault rate, and error rate from Application Signals.
      * Show CPU and memory from `AWS/ECS`.
    * **Lambda function:** Show invocations, errors, and duration from Lambda's metrics.
  * Show one row per requested platform resource, from the metrics AWS publishes by default:
    * **API Gateway:** Show request count, 4xx, 5xx, latency, and integration latency.
    * **RDS:** Show CPU utilization, connections, freeable memory, free storage space, and read and write latency.
      * Show CPU credit balance for a burstable instance class.
  * Add a text widget linking to every backend service dashboard and to the Application Signals console.
* Build one dashboard per backend service.
  * **Fargate service:**
    * Show request count, latency, fault rate, and error rate per operation and per dependency, from Application Signals.
    * Show runtime metrics from ADOT.
    * Show CPU and memory from `AWS/ECS`.
  * **Lambda function:**
    * Show invocations, errors, duration, and throttles from Lambda's metrics.
    * Show latency, faults, and errors per operation from Application Signals.
  * Add a text widget linking back to the overview dashboard.
* Label every line with its name, and every axis with its unit.
