---
description: ECR standards for infra code
paths:
  - "src/**"
  - "environments/**"
---

# ECR Standards

* Create one ECR repository per service in the shared stacks.
* Name each repository `{app}/{component}` (e.g. `shop/order-service`). Never include an environment.
* Make its image tags immutable.
* Allow the AWS account of every environment to pull and describe images, through the repository policy (`ecr:BatchGetImage`, `ecr:GetDownloadUrlForLayer`, `ecr:DescribeImages`).
