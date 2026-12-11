# 001: Initial architecture for Netflux on AWS

* **Date:** 2026-11-18
* **Task:** #1

## Context

Netflux needs AWS infrastructure for a static single-page frontend and three backend services, with PostgreSQL for persistence.

Requirements from the task:

* **Frontend:** static HTML, CSS, and JavaScript with hash-based routing (`#/...`), so every page loads from `index.html`. It calls the backend under `/api/*`.
* **Backend:** three Docker images listening on port `8080`.
  * movie-service: `/api/movies/*`, backed by `movie_db`.
  * user-service: `/api/users/*`, backed by `user_db`. Handles sign-up and login, and issues JWTs.
  * recommendation-service: `/api/recommendations/*`, calls movie-service and user-service.
* **Security:**
  * Generate an RSA key pair for JWTs. Inject the private key into user-service at startup, and publish the public key for validation.
  * No service validates JWTs. A managed AWS feature validates them upfront, extracts the user ID, and passes it in the `X-User-Id` header, which every service trusts.
  * `POST /api/users/login` and `POST /api/users/register` are public. Every other endpoint requires a valid JWT.
* **Secrets:** database credentials and the JWT private key live in Secrets Manager.
* **Domain:** undecided. Use the CloudFront domain for now.
* **Observability:** logs only. Traces and metrics are out of scope.

Clarifying answers that shaped the decision:

* **Compute:** ECS Fargate, over EKS on Fargate and Lambda container images.
* **API and JWT validation:** API Gateway HTTP API with its built-in JWT authorizer, over a REST API with a Lambda authorizer and an ALB with JWT verification.
* **Region:** `us-west-2` (US West (Oregon)), set in review.

Project constraints that fix the rest of the design:

* One shared Single-AZ RDS PostgreSQL `db.t4g.micro` instance, with per-service databases, users, and secrets created by a Node.js custom resource.
* The JWKS is served from a dedicated private S3 bucket behind its own CloudFront distribution, whose `*.cloudfront.net` domain is the JWT issuer. A custom resource generates the signing key on the first deploy only.
* The default `*.cloudfront.net` domain, with no Route 53 records, custom domain, or AWS WAF.
* `natGateways: 0` on the VPC, and one NAT gateway in its own stack. No VPC endpoints of any kind.

## Decision

* **Single front door:** one CloudFront distribution serves the site from a private S3 bucket (origin access control) and forwards `/api/*` to the HTTP API with caching disabled. Its default root object is `index.html`. Hash routing needs no rewrite function.
* **JWT issuer:** a second CloudFront distribution serves `/.well-known/openid-configuration` and `/.well-known/jwks.json` from a dedicated private S3 bucket. A custom resource, on the first deploy only, generates the RSA key pair, writes the private key and key ID to the signing key secret, and writes both documents to the bucket. The distribution's `https://<JWKS distribution domain>` is the issuer.
* **API:** an API Gateway HTTP API with a JWT authorizer (issuer: the JWKS distribution, audience: `netflux`).
  * Protected routes, one group per service, use the authorizer. Their integrations overwrite `X-User-Id` with the token's `sub` claim.
  * The two public user-service routes have no authorizer. Their integration removes any client-sent `X-User-Id`, so the header can't be spoofed.
  * Each integration is a private integration through one VPC link to the service's Cloud Map service.
* **Compute:** one ECS cluster and one Fargate service per backend (ARM64, 0.5 vCPU, 1 GB), in private subnets across two AZs, with target-tracking autoscaling owning the task count.
  * Each service registers `A` and `SRV` records in a Cloud Map private DNS namespace. API Gateway uses the `SRV` records; recommendation-service calls the others by their `A` records on port `8080`.
* **Data:** the shared RDS instance in isolated subnets holds `movie_db` and `user_db`. A VPC-attached custom resource Lambda creates each database and its owning user, with passwords from each service's secret.
* **Secrets and config:** Secrets Manager holds the RDS master credentials, the movie-service and user-service database secrets (`username`, `password`, `jdbcurl`), and the signing key secret (`private_key`, `kid`). SSM Parameter Store holds the non-sensitive values (issuer, audience, service base URLs). ECS injects all of them through the task's `secrets`.
* **Egress:** one NAT gateway is the only egress path, for image pulls, Secrets Manager, and CloudWatch Logs.
* **Observability:** every container ships logs with the `awslogs` driver to its own CloudWatch log group with finite retention. No Application Signals, Container Insights, or dashboards.

## Alternatives Considered

| Option | Why not |
| :--- | :--- |
| EKS on Fargate | Adds a cluster fee of $0.10/hour ($73.00/month) and Kubernetes to operate, for three services that ECS runs at no control-plane cost. |
| Lambda container images | Long-running Spring Boot services on port `8080` would need a web adapter and pay cold starts on every scale-out. |
| REST API with a Lambda authorizer | Validating tokens needs custom code, which the HTTP API's native JWT authorizer avoids. REST requests cost $3.50 per million against the HTTP API's $1.00. |
| REST API with its new JWT authorizer | Native validation now exists, but REST requests still cost $3.50 per million, and its VPC link needs an ALB or NLB, where the HTTP API integrates with Cloud Map directly. |
| ALB with JWT verification | Forwards the token as is, with no claim-to-header mapping for `X-User-Id`, and adds an always-on load balancer ($0.0225/hour, $16.43/month, plus LCUs). |
| ALB behind the HTTP API | Not needed: HTTP API private integrations route straight to Cloud Map services, so no load balancer is required. |
| Amazon Cognito as the issuer | user-service issues its own JWTs by requirement, so a user pool would be a redundant identity store. |
| VPC endpoints for AWS services | Forbidden by the project constraints. NAT is the only egress path. |

## Consequences

* **Gains:**
  * No service validates tokens. The gateway rejects invalid or missing tokens before any task runs.
  * Clients can't forge `X-User-Id`: protected routes overwrite it from the validated token, and public routes strip it.
  * No load balancers. API Gateway and recommendation-service reach tasks directly through Cloud Map.
  * The NAT gateway can be destroyed on its own to save cost when the environment is idle.
* **Costs:**
  * A single NAT gateway and a Single-AZ database are single points of failure, accepted for cost.
  * API Gateway reads the issuer's discovery document when the authorizer is created or updated, so the JWKS documents must be published before the API is deployed.
  * The signing key is never rotated by infra. Rotation needs a later decision.
  * `X-User-Id` is trusted by every service, so tasks must accept traffic only from the VPC link and named peer services.

## Cost Impact

Assumptions: one environment in `us-west-2` (US West (Oregon)); on-demand prices from the AWS Price List API, with CloudFront at its United States edge rates; 730 hours per month; one running task per service at 0.5 vCPU and 1 GB on ARM64; 20 GB of gp3 database storage; four secrets; free tiers not deducted unless stated.

### Always-On (per month)

| Component | Before (USD) | After (USD) | Change (USD) |
| :--- | :--- | :--- | :--- |
| ECS Fargate tasks (3) | 0.00 | 43.25 | +43.25 |
| RDS instance (`db.t4g.micro`, Single-AZ) | 0.00 | 11.68 | +11.68 |
| RDS storage (20 GB gp3) | 0.00 | 2.30 | +2.30 |
| NAT gateway | 0.00 | 32.85 | +32.85 |
| NAT gateway public IPv4 address | 0.00 | 3.65 | +3.65 |
| Secrets Manager (4 secrets) | 0.00 | 1.60 | +1.60 |
| Cloud Map registered instances (3) | 0.00 | 0.30 | +0.30 |
| Cloud Map private hosted zone | 0.00 | 0.50 | +0.50 |
| **Total** | 0.00 | 96.13 | +96.13 |

### Usage-Based

| Component | Unit | Before (USD) | After (USD) | Change (USD) |
| :--- | :--- | :--- | :--- | :--- |
| CloudFront data transfer out (US) | per 1 GB, after 1 TB free per month | 0.00 | 0.085 | +0.085 |
| CloudFront HTTPS requests | per 1M requests, after 10M free per month | 0.00 | 1.00 | +1.00 |
| API Gateway HTTP API | per 1M requests | 0.00 | 1.00 | +1.00 |
| NAT gateway data processing | per 1 GB | 0.00 | 0.045 | +0.045 |
| CloudWatch Logs ingestion (Standard) | per 1 GB | 0.00 | 0.50 | +0.50 |
| Secrets Manager API calls | per 10,000 calls | 0.00 | 0.05 | +0.05 |
| Cloud Map API calls | per 1M calls | 0.00 | 1.00 | +1.00 |
| S3 Standard storage (site and JWKS buckets) | per 1 GB-month | 0.00 | 0.023 | +0.023 |

## Changes

| Action | Component | Details |
| :--- | :--- | :--- |
| Add | VPC | Two AZs with public, private-with-egress (app), and private-isolated (database) subnet tiers; `natGateways: 0`. |
| Add | NAT gateway | One NAT gateway and its Elastic IP in a public subnet, in its own stack, shared by every private subnet. |
| Add | Security groups | One per backend service and one for the VPC link, in the network stack. Services accept `8080` from the VPC link; movie-service and user-service also accept it from recommendation-service. |
| Add | CloudFront distribution (site) | Default behavior to the site bucket with origin access control and default root object `index.html`; `/api/*` behavior to the HTTP API with caching disabled and all viewer headers except `Host`. |
| Add | S3 bucket (site) | Private bucket for the frontend build, readable only by the site distribution. |
| Add | CloudFront distribution (JWKS) | Serves the two `/.well-known/` documents; its domain is the JWT issuer. |
| Add | S3 bucket (JWKS) | Private bucket for the discovery document and key set, readable only by the JWKS distribution. |
| Add | Signing key secret | Secrets Manager JSON secret holding `private_key` and `kid`. |
| Add | Signing key custom resource | Lambda outside the VPC that, on the first deploy only, generates the RSA key pair and writes the secret and both JWKS documents. |
| Add | API Gateway HTTP API | Protected route groups for each service with the JWT authorizer, and public `POST /api/users/login` and `POST /api/users/register` routes. |
| Add | JWT authorizer | Issuer: the JWKS distribution URL. Audience: `netflux`. |
| Add | Integrations | One Cloud Map private integration per protected service, overwriting `X-User-Id` with the `sub` claim; one for the public user-service routes, removing `X-User-Id`. |
| Add | VPC link | One HTTP API VPC link in the app subnets, shared by every integration. |
| Add | ECR repositories | One per backend service, in the shared stacks. |
| Add | ECS cluster | One cluster for all backend services. |
| Add | Cloud Map namespace | Private DNS namespace for the environment's services. |
| Add | ECS Fargate services | movie-service, user-service, and recommendation-service, each with its own stack, task definition, execution and task roles, `A` and `SRV` records, and autoscaling. |
| Add | RDS PostgreSQL instance | Shared `db.t4g.micro` Single-AZ instance in the isolated subnets, encrypted, with generated master credentials and its own security group. |
| Add | Database secrets | movie-service and user-service secrets with `username`, `password`, and `jdbcurl`. |
| Add | Database setup custom resource | Node.js Lambda in the app subnets that creates `movie_db` and `user_db` and their owning users when missing, and does nothing on delete. |
| Add | SSM parameters | Issuer, audience, service base URLs, and the platform values each service stack reads. |
| Add | CloudWatch log groups | One per backend service and custom resource Lambda, with finite retention. |
| Add | Release roles | One per backend service and one for the site, trusting only the app repo's exact OIDC subject. |

## Out of Scope

* A custom domain, Route 53 records, ACM certificates, and AWS WAF.
* Traces, metrics, Application Signals, dashboards, and alarms.
* Signing key rotation.
* Database tables and seed data, owned by the app.
* Multi-AZ database and per-AZ NAT gateways.
