# 002: Add observability to Netflux

* **Date:** 2026-11-27
* **Task:** #4

## Context

ADR 001 shipped logs only. This task adds traces, metrics, logs, and dashboards, with no change to the app code.

Requirements from the task:

* **API Gateway:** an access log entry for every request, with the route, status, integration error, and authorizer error.
* **Backend services** (movie-service, user-service, recommendation-service):
  * **Traces:** trace every request, follow it across services, and show the calls on a service map.
  * **Metrics:** request count, latency, faults, errors, CPU, and memory per service.
  * **Dashboards:** one overview dashboard, and one dashboard per service.
  * Keep health checks out of the traces and the metrics.
* **Constraint:** no change to the app code.

Clarifying answers that shaped the decision:

* **Trace store:** classic X-Ray, the account's current trace segment destination, over Transaction Search, which would switch span storage for every app in the account and region to CloudWatch Logs.
* **Cost region:** `us-west-2` (US West (Oregon)), the deploy region, over the CLI's default `us-east-1`.
* **API Gateway on the overview dashboard:** add an API Gateway row built from its free default metrics, on top of the access logs.

Project rules that fix the rest of the design:

* Collect traces and metrics with Application Signals. Take CPU and memory from the free `AWS/ECS` metrics. Never turn on Container Insights.
* Create one Application Signals discovery per account. Put it and the X-Ray sampling rules in the shared stacks.
* Trace 100% of requests with X-Ray sampling rules, but not background work that isn't part of a request.
* No VPC endpoints. NAT stays the only egress path, now also for telemetry.

## Decision

* **Instrumentation without code changes:** each service's task definition gets two more containers, using the custom sidecar setup for ECS (the daemon strategy doesn't support Fargate):
  * An init container from the ADOT Java auto-instrumentation image. It copies the agent JAR into a shared task volume, then exits.
  * A CloudWatch agent sidecar, configured to receive Application Signals metrics and traces on `localhost:4316`.
  * The app container waits for the init container to succeed, mounts the volume, and loads the agent through `JAVA_TOOL_OPTIONS`. Its constant OTel settings go in plain `environment`, per the ECS instrumentation exception: Application Signals on, X-Ray sampler, `xray` and W3C propagators, OTLP endpoints on `localhost`, service name, and environment.
* **Cross-service traces and service map:** the agent propagates trace headers on recommendation-service's HTTP calls, so one request shows up as a single trace across services. Application Signals builds the service map from those spans, including calls to RDS.
* **Health checks kept out:**
  * The CloudWatch agent config has a `drop` rule on `Operation` = `GET /health`. Application Signals applies agent rules to both metrics and traces.
  * An X-Ray sampling rule with a 0% rate on URL path `/health` stops health checks being recorded as traces at all.
  * Container health checks (`curl` on `/health`) are the only health traffic. Cloud Map uses custom health checks, which send no HTTP requests.
* **100% request tracing:** a shared X-Ray sampling rule samples every request on URL path `/api/*` at a fixed rate of 1.0. Spans that don't match it (e.g. connection pool checks) fall through to the account's `Default` rule. The health rule takes priority over the request rule.
* **Discovery:** one `AWS::ApplicationSignals::Discovery` in a new shared observability stack, next to the two sampling rules.
* **API Gateway access logs:** the HTTP API's default stage writes JSON access logs to its own CloudWatch log group, with finite retention. Each entry holds the request ID, request time, source IP, HTTP method, `routeKey`, `status`, response latency, `integrationStatus`, `integrationErrorMessage`, and `authorizer.error`.
* **Dashboards:**
  * **Overview** (a new per-environment observability stack): one graph per metric with one line per service, for request count, p99 latency, fault rate, and error rate (Application Signals) and for CPU and memory (`AWS/ECS`). Plus an API Gateway row (count, 4xx, 5xx, latency, integration latency) and a text widget linking to each service dashboard and to the Application Signals console.
  * **Per service** (in each service's own stack): request count, latency, fault rate, and error rate per operation and per dependency (Application Signals), JVM runtime metrics from ADOT, CPU and memory (`AWS/ECS`), and a text widget linking back to the overview.
  * Every line is labeled with its name, and every axis with its unit.
* **Permissions:** each task role gets the permissions the CloudWatch agent needs to publish Application Signals metrics, send X-Ray segments, and read sampling rules. Execution roles are unchanged, apart from pulling the two public images through NAT.
* **Logs:** each CloudWatch agent sidecar uses the `awslogs` driver with its own log group, with the same finite retention as the app's log group.

## Alternatives Considered

| Option | Why not |
| :--- | :--- |
| Container Insights | Forbidden by the project rules; `AWS/ECS` already gives CPU and memory for free. |
| CloudWatch agent as an ECS daemon | The daemon strategy doesn't support Fargate. |
| Transaction Search | Switches span storage for the whole account and region. Rejected in clarification in favor of the current classic X-Ray mode. |
| X-Ray SDK or OTel code in the services | Needs app code changes, which the task forbids. The ADOT Java agent instruments the services with no code changes. |
| API Gateway X-Ray tracing | X-Ray supports active tracing only for REST APIs, not HTTP APIs. Moving to a REST API would cost $3.50 per million requests instead of $1.00, so traces start at the services. |
| API Gateway access logs to Firehose or S3 | HTTP API access logs go only to CloudWatch Logs; vended delivery to S3 and Firehose is for REST API execution logs. |
| Excluding health checks with sampling only | Sampling decides only which traces are recorded. The agent's `drop` rule is what keeps health checks out of the metrics. |
| Amazon Managed Grafana dashboards | A workspace needs at least one editor license at $9 per month, plus $5 per viewer. CloudWatch dashboards meet the requirement, and three of them are in the free tier. |
| VPC endpoints for CloudWatch and X-Ray | Forbidden by the project constraints. Telemetry leaves through NAT. |

## Consequences

* **Gains:**
  * Every request through a backend service is traced and shows up on one service map, including recommendation-service's calls to movie-service and user-service, and the services' calls to RDS.
  * Request, latency, fault, and error metrics per service, operation, and dependency, with no app code change.
  * Access logs explain gateway-side failures (authorizer rejections, integration errors) that never reach a service.
* **Costs:**
  * Two more containers per task share the existing 0.5 vCPU and 1 GB. The Java agent adds startup time and memory, so watch for slower task starts and memory pressure.
  * Telemetry adds NAT data processing. If the NAT stack is destroyed, the services lose telemetry along with every other egress.
  * The sampling rules and discovery are account- and region-wide, so they apply to every app in `us-west-2` in this account.
  * Spans outside `/api/*` and `/health` fall to the account's `Default` rule (1 per second plus 5%), so some background spans may still be recorded.
  * The task definitions change, so each service rolls out new tasks on the deploy after merge.

## Cost Impact

Assumptions: one environment in `us-west-2` (US West (Oregon)); on-demand prices from the AWS Price List API; four CloudWatch dashboards; the instrumentation containers run inside the existing tasks with no change to task size; free tiers not deducted unless stated.

### Always-On (per month)

| Component | Before (USD) | After (USD) | Change (USD) |
| :--- | :--- | :--- | :--- |
| CloudWatch dashboards (4) | 0.00 | 12.00 | +12.00 |
| ADOT init and CloudWatch agent containers | 0.00 | 0.00 | 0.00 |
| **Total** | 0.00 | 12.00 | +12.00 |

The always-free tier covers 3 dashboards of up to 50 metrics each, which would bring the dashboards down to $3.00.

### Usage-Based

| Component | Unit | Before (USD) | After (USD) | Change (USD) |
| :--- | :--- | :--- | :--- | :--- |
| Application Signals | per 1M signals, first 100M per month | 0.00 | 1.50 | +1.50 |
| X-Ray traces recorded | per 1M traces, after 100,000 free per month | 0.00 | 5.00 | +5.00 |
| X-Ray traces retrieved or scanned | per 1M traces, after 1M free per month | 0.00 | 0.50 | +0.50 |
| CloudWatch Logs ingestion (Standard), now also API Gateway access logs and agent logs | per 1 GB | 0.50 | 0.50 | 0.00 |
| NAT gateway data processing, now also telemetry and the two public images | per 1 GB | 0.045 | 0.045 | 0.00 |

Every inbound request and outbound call a service makes counts as an Application Signal, and so do the runtime metrics. A request to recommendation-service produces several signals.

## Changes

| Action | Component | Details |
| :--- | :--- | :--- |
| Add | Application Signals discovery | One `AWS::ApplicationSignals::Discovery` in a new shared observability stack. |
| Add | X-Ray sampling rules | In the shared observability stack: URL path `/health` at a 0% rate, then `/api/*` at a 100% rate. |
| Modify | ECS task definitions | Each service gets an ADOT Java init container, a CloudWatch agent sidecar with the Application Signals config and the `GET /health` drop rule, a shared volume, and agent and OTel settings on the app container. Task size is unchanged. |
| Modify | ECS task roles | Permission to publish Application Signals metrics and X-Ray segments, and to read sampling rules. |
| Add | CloudWatch log groups (agent) | One per service for the CloudWatch agent sidecar, with finite retention. |
| Modify | API Gateway HTTP API stage | JSON access logging with the route, status, integration error, and authorizer error. |
| Add | CloudWatch log group (API access logs) | One for the HTTP API stage, with finite retention. |
| Add | Overview dashboard | In a new per-environment observability stack: service golden metrics, CPU and memory, an API Gateway row, and links. |
| Add | Service dashboards | One per service, in its own stack: per-operation and per-dependency metrics, JVM runtime metrics, CPU and memory, and a link back to the overview. |

## Out of Scope

* Alarms and SLOs.
* RDS metrics and dashboards.
* Observability for the custom-resource Lambdas, which keep their logs only.
* Tracing through CloudFront and API Gateway.
* Transaction Search and changes to the account's `Default` sampling rule.
* Trace-to-log correlation, which needs logging changes in the app.
