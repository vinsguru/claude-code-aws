---
description: Release role standards for infra code
paths:
  - "src/**"
  - "environments/**"
---

# Release Role Standards

## Trust

* Give every releasable component (e.g. a backend service, a static site) a release role in the stack that owns it.
* Trust only the app repo's exact OIDC subject for the stack's environment, built from the repo's subject format. Never use a wildcard subject.
* Import the account's GitHub OIDC provider by ARN. Never create it in a CDK stack.
* Read the role's physical name from config.

## Permissions

* Grant a service's release role only:
  * `cloudformation:UpdateStack` and `cloudformation:DescribeStacks` on its own stack.
  * Pull, push, and describe images on its own ECR repository (`grantPullPush` plus `ecr:DescribeImages`).
  * `ssm:GetParameters` on every SSM parameter its stack's template reads, including the CDK bootstrap version parameter.
* Grant a site's release role only:
  * Object read, write, delete, and list on its own site bucket.
  * `cloudfront:CreateInvalidation` on its own distribution.
  * `cloudformation:DescribeStacks` on its own stack.
* Never grant `iam:PassRole`. A stack update without a role ARN reuses the stack's execution role.

## Outputs

* Output every value a release workflow reads (e.g. a site's bucket name and distribution ID).
