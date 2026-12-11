---
description: Project-specific infra constraints (not generic best practices)
---

# Project Constraints

## Database

* **Shared Instance:** Provision one shared RDS instance in Single-AZ mode (`db.t4g.micro`).
  * Set no instance-level `databaseName`.
  * Generate the master credentials with `DatabaseSecret`.
* **Per-Service Secrets:** Give every database-backed service its own Secrets Manager secret, containing:
  * `username`: the service's database user.
  * `password`: generated with `generateSecretString`.
  * `jdbcurl`: built from the RDS endpoint, port `5432`, and the service's database name (`jdbc:postgresql://${rds.endpoint}:${port}/${service_db}`).
* **Database Setup:** Create each service's database and user with a custom resource in the stack that owns the instance.
  * Write its Lambda in Node.js with `NodejsFunction`, using the `pg` driver.
  * Start the function code with a comment explaining what it does.
  * Run the Lambda in the VPC's private subnets, with access to the instance.
  * Make that stack depend on the NAT stack, since NAT is the Lambda's only path to Secrets Manager.
  * Create each database and user only when missing, and set the user's password from its secret.
  * Make each user the owner of its own database, so the app can create its tables.
  * Do nothing on a Delete event.
* Leave tables and seed data to the app.

## Edge Routing

* Use the default `*.cloudfront.net` domain. Never add Route 53 or a custom domain.
* Never attach AWS WAF to a CloudFront distribution.

## JWT Issuer

* Host the JWKS in a dedicated private S3 bucket behind its own CloudFront distribution.
  * Serve `/.well-known/openid-configuration` and `/.well-known/jwks.json` from it.
  * Use its `*.cloudfront.net` domain as the JWT issuer.
* Never serve the JWKS from the site bucket or the site distribution.
* Create the JWKS bucket and distribution in the same stack as the signing key secret, or in an earlier one.
* Generate the signing key with a custom resource in that same stack, on the first deploy only:
  * Generate an RSA key pair, and write the private key to the signing key secret.
  * Write `/.well-known/jwks.json` and `/.well-known/openid-configuration` to the JWKS bucket.
  * Never regenerate the key on a later deploy.

## NAT Gateway

* **Separate Stack:** Set `natGateways: 0` on the network stack's VPC, and create NAT in its own stack so it can be created and destroyed on its own.
* **Single NAT Gateway:** Use one NAT gateway shared across all AZs.
  * Hardcode the count to 1 in the stack. Never read it from config.
* **L1 Allowed:** Use L1 constructs in the NAT stack.

## No VPC Endpoints

* Never create an `AWS::EC2::VPCEndpoint` of any kind. NAT is the only egress path.
* Keep the API Gateway VPC link (`AWS::ApiGatewayV2::VpcLink`). It isn't a VPC endpoint.
