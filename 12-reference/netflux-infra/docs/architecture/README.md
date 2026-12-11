# Netflux Architecture

Netflux serves a static single-page app and three containerized Spring services behind one CloudFront distribution, with API Gateway validating JWTs before requests reach ECS Fargate tasks backed by a shared RDS PostgreSQL instance.

**Tech:** CloudFront, S3, API Gateway HTTP API, ECS Fargate, Cloud Map, RDS PostgreSQL, Secrets Manager, Systems Manager Parameter Store, Lambda, NAT gateway, CloudWatch Logs, CloudWatch Application Signals, AWS X-Ray, CloudWatch dashboards

[Overview](#overview) · [Network](#network) · [Compute](#compute) · [Data](#data) · [Observability](#observability) · [Components](#components) · [Configuration](#configuration) · [Cost](#cost) · [Assumptions](#assumptions) · [Decisions](#decisions)

## Overview

The request path from the browser to the site, the API, and the backend services.

```mermaid
flowchart LR
  User["Browser"]

  subgraph Edge["Edge & Delivery"]
    CF["Amazon CloudFront"]
    SiteBucket["Amazon S3 site bucket"]
    JwksCF["Amazon CloudFront JWKS"]
    JwksBucket["Amazon S3 JWKS bucket"]
  end

  subgraph API["API & Auth"]
    APIGW["Amazon API Gateway HTTP API"]
    Authz["JWT authorizer"]
  end

  subgraph VPC["VPC (Private Subnets)"]
    Movie["movie-service"]
    UserSvc["user-service"]
    Reco["recommendation-service"]
    RDS["Amazon RDS PostgreSQL"]
  end

  User -->|HTTPS| CF
  CF -->|static| SiteBucket
  CF -->|"/api/*"| APIGW
  APIGW --> Authz
  Authz -->|keys| JwksCF
  JwksCF --> JwksBucket
  APIGW -->|VPC link| Movie
  APIGW -->|VPC link| UserSvc
  APIGW -->|VPC link| Reco
  Reco -->|HTTP| Movie
  Reco -->|HTTP| UserSvc
  Movie -->|SQL| RDS
  UserSvc -->|SQL| RDS

  classDef compute    fill:#ED7100,stroke:#232F3E,color:#fff
  classDef storage    fill:#7AA116,stroke:#232F3E,color:#fff
  classDef database   fill:#C925D1,stroke:#232F3E,color:#fff
  classDef network    fill:#8C4FFF,stroke:#232F3E,color:#fff
  classDef security   fill:#DD344C,stroke:#232F3E,color:#fff
  classDef integration fill:#E7157B,stroke:#232F3E,color:#fff
  classDef external   fill:#FFFFFF,stroke:#232F3E,color:#232F3E

  class User external
  class CF,JwksCF network
  class SiteBucket,JwksBucket storage
  class APIGW integration
  class Authz security
  class Movie,UserSvc,Reco compute
  class RDS database
```

Layers: [Network](#network) · [Compute](#compute) · [Data](#data) · [Observability](#observability)

## Network

The VPC's three subnet tiers across two AZs, the single NAT gateway, and what runs in each tier.

```mermaid
flowchart TB
  Internet["Internet"]

  subgraph VPC["VPC, 2 AZs"]
    subgraph Public["Public subnets"]
      NAT["NAT gateway"]
    end
    subgraph App["Private subnets with egress"]
      Link["VPC link"]
      Tasks["ECS Fargate tasks"]
      DbSetup["AWS Lambda DB setup"]
    end
    subgraph Db["Private isolated subnets"]
      RDS["Amazon RDS PostgreSQL"]
    end
  end

  Link -->|8080| Tasks
  Tasks -->|5432| RDS
  DbSetup -->|5432| RDS
  Tasks -->|egress| NAT
  DbSetup -->|egress| NAT
  NAT --> Internet

  classDef compute    fill:#ED7100,stroke:#232F3E,color:#fff
  classDef storage    fill:#7AA116,stroke:#232F3E,color:#fff
  classDef database   fill:#C925D1,stroke:#232F3E,color:#fff
  classDef network    fill:#8C4FFF,stroke:#232F3E,color:#fff
  classDef security   fill:#DD344C,stroke:#232F3E,color:#fff
  classDef integration fill:#E7157B,stroke:#232F3E,color:#fff
  classDef external   fill:#FFFFFF,stroke:#232F3E,color:#232F3E

  class Internet external
  class NAT,Link network
  class Tasks,DbSetup compute
  class RDS database
```

## Compute

The API routes, the authorizer, the ECS services, Cloud Map, and who calls whom.

```mermaid
flowchart LR
  subgraph APIGW["Amazon API Gateway HTTP API"]
    Public["Public user routes"]
    Protected["Protected routes"]
    Authz["JWT authorizer"]
  end

  Link["VPC link"]
  CloudMap["AWS Cloud Map"]

  subgraph Cluster["Amazon ECS cluster"]
    Movie["movie-service"]
    UserSvc["user-service"]
    Reco["recommendation-service"]
  end

  Protected --> Authz
  Public --> Link
  Protected --> Link
  Link -->|discover| CloudMap
  Link --> Cluster
  Reco -->|resolve| CloudMap
  Reco -->|HTTP| Movie
  Reco -->|HTTP| UserSvc

  classDef compute    fill:#ED7100,stroke:#232F3E,color:#fff
  classDef storage    fill:#7AA116,stroke:#232F3E,color:#fff
  classDef database   fill:#C925D1,stroke:#232F3E,color:#fff
  classDef network    fill:#8C4FFF,stroke:#232F3E,color:#fff
  classDef security   fill:#DD344C,stroke:#232F3E,color:#fff
  classDef integration fill:#E7157B,stroke:#232F3E,color:#fff
  classDef external   fill:#FFFFFF,stroke:#232F3E,color:#232F3E

  class Public,Protected integration
  class Authz security
  class Link,CloudMap network
  class Movie,UserSvc,Reco compute
```

## Data

Each component and the stores it uses, grouped by AWS service.

```mermaid
flowchart LR
  Movie["movie-service"]
  UserSvc["user-service"]
  Reco["recommendation-service"]
  DbSetup["DB setup Lambda"]
  KeyGen["Signing key Lambda"]
  CF["CloudFront"]

  subgraph SM["Secrets Manager"]
    MasterSecret["RDS master"]
    MovieSecret["movie DB"]
    UserSecret["user DB"]
    KeySecret["Signing key"]
  end

  subgraph PS["Parameter Store"]
    JwtParams["JWT issuer, audience"]
    UrlParams["Service URLs"]
  end

  subgraph RDS["RDS PostgreSQL"]
    MovieDb["movie_db"]
    UserDb["user_db"]
  end

  subgraph S3["S3"]
    SiteBucket["Site"]
    JwksBucket["JWKS"]
  end

  Movie -->|read| SM
  Movie -->|SQL| RDS
  UserSvc -->|read| SM
  UserSvc -->|read| PS
  UserSvc -->|SQL| RDS
  Reco -->|read| PS
  DbSetup -->|read| SM
  DbSetup -->|create| RDS
  KeyGen -->|write| SM
  KeyGen -->|write| S3
  CF -->|read| S3

  classDef compute    fill:#ED7100,stroke:#232F3E,color:#fff
  classDef storage    fill:#7AA116,stroke:#232F3E,color:#fff
  classDef database   fill:#C925D1,stroke:#232F3E,color:#fff
  classDef network    fill:#8C4FFF,stroke:#232F3E,color:#fff
  classDef security   fill:#DD344C,stroke:#232F3E,color:#fff
  classDef integration fill:#E7157B,stroke:#232F3E,color:#fff
  classDef external   fill:#FFFFFF,stroke:#232F3E,color:#232F3E

  class Movie,UserSvc,Reco,DbSetup,KeyGen compute
  class CF network
  class MasterSecret,MovieSecret,UserSecret,KeySecret security
  class JwtParams,UrlParams integration
  class MovieDb,UserDb database
  class SiteBucket,JwksBucket storage
```

Each service reads only its own entries in a group: movie-service its DB secret; user-service its DB secret, the signing key, and the JWT parameters; recommendation-service the service URLs; the DB setup Lambda the master and both DB secrets.

### Signing Key Lifecycle

The custom resource creates the key once; every later deploy leaves the secret and the JWKS documents unchanged.

```mermaid
stateDiagram-v2
  [*] --> Absent
  Absent --> Published: first deploy
  Published --> Deleted: stack delete
  Deleted --> [*]
```

## Observability

Each service's ADOT Java agent sends metrics and traces to a CloudWatch agent sidecar in its task, which drops health checks and publishes to Application Signals and X-Ray. Containers, the API stage, and the custom resource Lambdas write logs to CloudWatch Logs, and ECS publishes CPU and memory.

```mermaid
flowchart LR
  subgraph Task["ECS Fargate task, per service"]
    App["movie-service, user-service, recommendation-service"]
    Agent["Amazon CloudWatch agent"]
  end

  APIGW["Amazon API Gateway HTTP API"]
  Lambdas["AWS Lambda custom resources"]
  ECS["Amazon ECS"]
  AppSignals["Amazon CloudWatch Application Signals"]
  XRay["AWS X-Ray"]
  Logs["Amazon CloudWatch Logs"]
  Metrics["Amazon CloudWatch metrics"]
  Dashboards["Amazon CloudWatch dashboards"]

  App -->|"metrics, traces"| Agent
  Agent -->|metrics| AppSignals
  Agent -->|traces| XRay
  App -->|logs| Logs
  Agent -->|logs| Logs
  APIGW -->|"access logs"| Logs
  APIGW -->|metrics| Metrics
  Lambdas -->|logs| Logs
  ECS -->|"CPU, memory"| Metrics
  AppSignals --> Dashboards
  Metrics --> Dashboards

  classDef compute    fill:#ED7100,stroke:#232F3E,color:#fff
  classDef storage    fill:#7AA116,stroke:#232F3E,color:#fff
  classDef database   fill:#C925D1,stroke:#232F3E,color:#fff
  classDef network    fill:#8C4FFF,stroke:#232F3E,color:#fff
  classDef security   fill:#DD344C,stroke:#232F3E,color:#fff
  classDef integration fill:#E7157B,stroke:#232F3E,color:#fff
  classDef external   fill:#FFFFFF,stroke:#232F3E,color:#232F3E

  class App,Agent,Lambdas,ECS compute
  class APIGW integration
  class AppSignals,XRay,Logs,Metrics,Dashboards integration
```

## Components

### Edge & Delivery

* **CloudFront distribution (site):** the single front door, on its default `*.cloudfront.net` domain.
  * Default behavior: the site bucket through origin access control, default root object `index.html`. Hash routing (`#/...`) needs no rewrite function.
  * `/api/*` behavior: the HTTP API, with caching disabled and the `ALL_VIEWER_EXCEPT_HOST_HEADER` origin request policy, since API Gateway rejects a forwarded `Host` header.
  * No WAF, Route 53, or custom domain. Always-free tier: 1 TB out and 10M HTTPS requests per month.
* **S3 bucket (site):** private, readable only by the site distribution. The site release role writes the build.
* **CloudFront distribution (JWKS):** serves `/.well-known/openid-configuration` and `/.well-known/jwks.json`. Its URL is the JWT issuer. Must be publicly reachable, since API Gateway fetches the discovery document and key set from the internet.
* **S3 bucket (JWKS):** private, readable only by the JWKS distribution. Written only by the signing key custom resource.

### API & Auth

* **API Gateway HTTP API:** $1.00 per million requests, against $3.50 for a REST API, with native JWT validation and Cloud Map private integrations.
  * Protected routes: `ANY` on each service's path group (`/api/movies/*`, `/api/users/*`, `/api/recommendations/*`), all with the JWT authorizer.
  * Public routes: `POST /api/users/login` and `POST /api/users/register`, with no authorizer.
* **JWT authorizer:** issuer `https://<JWKS distribution domain>`, audience `netflux`. Checks signature, issuer, audience, and expiry before any task is called.
* **Integrations:** private HTTP proxy integrations through the VPC link to each service's Cloud Map service.
  * Protected integrations map `overwrite:header.X-User-Id` from `$context.authorizer.claims.sub`.
  * The public user-service integration maps `remove:header.X-User-Id`, so clients can't spoof it.
* **Access logs:** the default stage writes JSON access logs to its own CloudWatch log group: request ID, time, source IP, method, `routeKey`, `status`, response latency, `integrationStatus`, `integrationErrorMessage`, and `authorizer.error`. HTTP APIs support only CloudWatch Logs for access logs, and no X-Ray tracing.
* **VPC link:** one HTTP API VPC link in the app subnets, with its own security group, shared by every integration. No load balancer needed.
* **Signing key custom resource:** a Lambda outside the VPC that, on the first deploy only, generates an RSA key pair, writes `private_key` and `kid` to the signing key secret, and writes both JWKS documents. It never regenerates the key.

### Compute

* **ECS cluster:** one cluster for all three services. No Container Insights.
* **ECS Fargate services:** movie-service, user-service, and recommendation-service, each in its own stack.
  * ARM64, 0.5 vCPU and 1 GB per task, container port `8080`, health check on `/health`.
  * Private app subnets in two AZs, no public IP.
  * Target-tracking autoscaling owns the task count; zero tasks until the first image is released.
  * Deployment circuit breaker with rollback, minimum healthy percent 100.
  * Separate execution and task roles; images from the service's own ECR repository.
  * Two instrumentation containers per task, sharing the task's CPU and memory: an ADOT Java init container that copies the agent JAR into a shared volume, and a CloudWatch agent sidecar (the daemon strategy doesn't support Fargate). Both images are pulled from public ECR through NAT.
  * The task role can publish Application Signals metrics and X-Ray segments, and read sampling rules.
* **Cloud Map private DNS namespace:** each service registers `A` and `SRV` records as `{service}.{env}.internal`. API Gateway uses `SRV`; recommendation-service resolves `A`.
* **Security groups:** movie-service and user-service accept `8080` from the VPC link and recommendation-service; recommendation-service accepts `8080` from the VPC link only. Services trust `X-User-Id`, so nothing else reaches them.
* **ECR repositories:** one per service, in the shared stacks, with immutable tags.
* **Release roles:** one per service and one for the site, each trusting only the app repo's exact OIDC subject for the environment.

### Data

* **RDS PostgreSQL:** one shared `db.t4g.micro` Single-AZ instance in the isolated subnets, port `5432`, storage encrypted, no backups retained, no instance-level database name. Its security group accepts `5432` from movie-service, user-service, and the database setup Lambda.
* **Database setup custom resource:** a Node.js Lambda (`pg` driver) in the app subnets. It creates `movie_db` and `user_db` and their users when missing, sets each password from its secret, makes each user its database's owner, and does nothing on delete. It reaches Secrets Manager through NAT, so its stack depends on the NAT stack.
* **Secrets Manager:** the RDS master credentials, a JSON secret per database-backed service (`username`, `password`, `jdbcurl`), and the signing key secret (`private_key`, `kid`).
* **SSM Parameter Store:** standard `String` parameters for the JWT issuer, audience, the service base URLs, and the platform values each service stack reads.

### Network

* **VPC:** two AZs with public, private-with-egress, and private-isolated tiers; `natGateways: 0`.
* **NAT gateway:** one NAT gateway in its own stack, the only egress path for image pulls, Secrets Manager, SSM, and CloudWatch Logs. No VPC endpoints.

### Observability

* **Application Signals:** traces and metrics from every backend service, with no app code change. One discovery resource per account, in a shared observability stack. Request count, latency, faults, and errors per service, operation, and dependency, plus JVM runtime metrics. Billed per signal.
* **AWS X-Ray (classic mode):** stores the traces, the account's current trace destination. Trace headers propagate on recommendation-service's calls, so one request is one trace, and the service map shows every service and its calls to RDS.
* **X-Ray sampling rules:** in the shared observability stack. URL path `/health` at a 0% rate, then `/api/*` at a 100% rate. Spans matching neither fall to the account's `Default` rule.
* **CloudWatch agent sidecar:** receives OTLP on `localhost:4316`. Its `drop` rule on `Operation` = `GET /health` keeps health checks out of both the metrics and the traces.
* **CPU and memory:** from the free `AWS/ECS` service metrics. No Container Insights.
* **CloudWatch Logs:** the `awslogs` driver on every container, including each CloudWatch agent sidecar, each with its own log group. Plus the API stage's access log group and the custom resource Lambdas' log groups. Retention is finite (7 to 14 days in `dev`).
* **Dashboards:**
  * **Overview** (a per-environment observability stack): one graph per metric with one line per service, for request count, p99 latency, fault rate, error rate, CPU, and memory. Plus an API Gateway row (count, 4xx, 5xx, latency, integration latency), and links to each service dashboard and to the Application Signals console.
  * **Per service** (in the service's own stack): request count, latency, fault rate, and error rate per operation and per dependency, JVM runtime metrics, CPU and memory, and a link back to the overview.
  * Every line is labeled with its name, and every axis with its unit.

## Configuration

### All backend services (instrumentation)

Constant instrumentation settings, set in each app container's plain `environment` under the ECS instrumentation exception.

| Name | Type | Value / Secret Reference |
| :--- | :--- | :--- |
| `JAVA_TOOL_OPTIONS` | environment | `-javaagent:<shared volume path>/javaagent.jar` |
| `OTEL_RESOURCE_ATTRIBUTES` | environment | `service.name=<service name>,deployment.environment=<environment>` |
| `OTEL_AWS_APPLICATION_SIGNALS_ENABLED` | environment | `true` |
| `OTEL_AWS_APPLICATION_SIGNALS_EXPORTER_ENDPOINT` | environment | `http://localhost:4316/v1/metrics` |
| `OTEL_EXPORTER_OTLP_TRACES_ENDPOINT` | environment | `http://localhost:4316/v1/traces` |
| `OTEL_EXPORTER_OTLP_PROTOCOL` | environment | `http/protobuf` |
| `OTEL_METRICS_EXPORTER` | environment | `none` |
| `OTEL_LOGS_EXPORTER` | environment | `none` |
| `OTEL_TRACES_SAMPLER` | environment | `xray` |
| `OTEL_PROPAGATORS` | environment | `tracecontext,baggage,b3,xray` |

### CloudWatch agent sidecar

| Name | Type | Value / Secret Reference |
| :--- | :--- | :--- |
| `CW_CONFIG_CONTENT` | environment | Agent JSON enabling `application_signals` under `logs.metrics_collected` and `traces.traces_collected`, with a `drop` rule on `Operation` = `GET /health` |

### movie-service

| Name | Type | Value / Secret Reference |
| :--- | :--- | :--- |
| `SPRING_DATASOURCE_URL` | secret | `<movie-service DB secret>` → `jdbcurl` |
| `SPRING_DATASOURCE_USERNAME` | secret | `<movie-service DB secret>` → `username` |
| `SPRING_DATASOURCE_PASSWORD` | secret | `<movie-service DB secret>` → `password` |

### user-service

| Name | Type | Value / Secret Reference |
| :--- | :--- | :--- |
| `SPRING_DATASOURCE_URL` | secret | `<user-service DB secret>` → `jdbcurl` |
| `SPRING_DATASOURCE_USERNAME` | secret | `<user-service DB secret>` → `username` |
| `SPRING_DATASOURCE_PASSWORD` | secret | `<user-service DB secret>` → `password` |
| `RSA_PRIVATE-KEY` | secret | `<signing key secret>` → `private_key` |
| `RSA_KEY-ID` | secret | `<signing key secret>` → `kid` |
| `APP_JWT_ISSUER` | secret (SSM) | `<JWT issuer parameter>`: `https://<JWKS distribution domain>` |
| `APP_JWT_AUDIENCE` | secret (SSM) | `<JWT audience parameter>`: `netflux` |

### recommendation-service

| Name | Type | Value / Secret Reference |
| :--- | :--- | :--- |
| `APP_USER-SERVICE_BASE-URL` | secret (SSM) | `<user-service base URL parameter>`: `http://user-service.{env}.internal:8080` |
| `APP_MOVIE-SERVICE_BASE-URL` | secret (SSM) | `<movie-service base URL parameter>`: `http://movie-service.{env}.internal:8080` |

## Cost

Assumptions: one environment in `us-west-2` (US West (Oregon)); on-demand prices from the AWS Price List API, with CloudFront at its United States edge rates; 730 hours per month; one running task per service at 0.5 vCPU and 1 GB on ARM64; 20 GB of gp3 database storage; four secrets; four CloudWatch dashboards; instrumentation containers inside the existing tasks with no change to task size; free tiers not deducted unless stated.

### Always-On (per month)

| Component | Cost (USD) | Basis |
| :--- | :--- | :--- |
| ECS Fargate tasks (3) | 43.25 | 3 x (0.5 vCPU x $0.03238 + 1 GB x $0.00356) x 730 h |
| RDS instance (`db.t4g.micro`, Single-AZ) | 11.68 | $0.016 x 730 h |
| RDS storage (20 GB gp3) | 2.30 | 20 GB x $0.115 |
| NAT gateway | 32.85 | $0.045 x 730 h |
| NAT gateway public IPv4 address | 3.65 | $0.005 x 730 h |
| Secrets Manager (4 secrets) | 1.60 | 4 x $0.40 |
| Cloud Map registered instances (3) | 0.30 | 3 x $0.10 |
| Cloud Map private hosted zone | 0.50 | 1 x $0.50 |
| CloudWatch dashboards (4) | 12.00 | 4 x $3.00; the always-free tier of 3 dashboards (up to 50 metrics each) would bring this to $3.00 |
| **Total** | 108.13 | |

### Usage-Based

| Component | Unit | Cost (USD) | Basis |
| :--- | :--- | :--- | :--- |
| CloudFront data transfer out (US) | per 1 GB | 0.085 | First 10 TB tier, after 1 TB free per month |
| CloudFront HTTPS requests | per 1M requests | 1.00 | $0.0100 per 10,000, after 10M free per month |
| API Gateway HTTP API | per 1M requests | 1.00 | First 300M requests per month |
| NAT gateway data processing | per 1 GB | 0.045 | Image pulls, secrets, log shipping, and telemetry |
| CloudWatch Logs ingestion (Standard) | per 1 GB | 0.50 | Container, agent, Lambda, and API Gateway access logs |
| Application Signals | per 1M signals | 1.50 | First 100M per month; each inbound request, outbound call, and runtime metric counts |
| X-Ray traces recorded | per 1M traces | 5.00 | After 100,000 free per month |
| X-Ray traces retrieved or scanned | per 1M traces | 0.50 | After 1M free per month |
| Secrets Manager API calls | per 10,000 calls | 0.05 | Task starts and custom resource runs |
| Cloud Map API calls | per 1M calls | 1.00 | Instance discovery |
| S3 Standard storage | per 1 GB-month | 0.023 | Site and JWKS buckets |

## Assumptions

* A single NAT gateway and a Single-AZ database are single points of failure, accepted for cost.
* user-service puts the user ID in the token's `sub` claim and issues tokens with `aud` = `netflux` and `iss` = the issuer parameter. API Gateway passes claims as JSON text, so the `X-User-Id` value format must be confirmed during implementation.
* Every image listens on `8080`, returns HTTP 200 on `/health`, and includes `curl`.
* The JWKS documents are published before the API's authorizer is created, since API Gateway reads the discovery document at that point.
* The signing key is never rotated by infra. Rotation needs a later decision.
* Cost figures cover one running task per service; autoscaling adds about $14.42 per extra task per month.
* The ADOT agent and CloudWatch agent fit in each task's existing 0.5 vCPU and 1 GB. Watch for slower starts and memory pressure; a larger task size would need a later decision.
* Health checks appear as the `GET /health` operation. If the services expose health on another route, the drop rule and sampling rule must match it.
* The X-Ray sampling rules and Application Signals discovery are account- and region-wide. The account already lists services in Application Signals, so the discovery resource must deploy cleanly where discovery is already on.
* Background spans outside `/api/*` fall to the account's `Default` sampling rule (1 per second plus 5%), which this design leaves unchanged.
* Telemetry leaves through NAT. Destroying the NAT stack stops telemetry along with all other egress.

## Decisions

| ADR | Title |
| :--- | :--- |
| 001 | [Initial architecture for Netflux on AWS](adr/001-initial-architecture.md) |
| 002 | [Add observability to Netflux](adr/002-add-observability.md) |
