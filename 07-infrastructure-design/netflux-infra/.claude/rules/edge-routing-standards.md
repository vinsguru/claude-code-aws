---
description: Edge Routing Standards for infra code
paths:
  - "src/**"
  - "environments/**"
  - "cdk.json"
---

# Edge Routing Standards

## Origin Access

* Grant a resource-based policy (e.g. bucket policy, origin access control) access only to the specific consumer that needs it.

## Caching

* Disable caching on every CloudFront behavior that serves an API path (e.g. `/api/*`).
* Tune cache policies only on static-asset behaviors.

## Default Root Object

* Set the distribution's default root object to `index.html`.

## Origin Request Policy

* Use `OriginRequestPolicy.ALL_VIEWER_EXCEPT_HOST_HEADER` on every behavior whose origin is API Gateway.
  * Never forward the viewer's `Host` header (`ALL_VIEWER`). API Gateway rejects it with `403 Forbidden`.

## JWT Authorizer Claims

* Reference a JWT claim in parameter mappings or access-log context variables as `authorizer.claims.<property>`.
