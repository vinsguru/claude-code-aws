# Checks: API Gateway

Applies to: `AWS::ApiGatewayV2::Api`.

* Find the route that matches the request's method and path.
* Check the route's authorizer (issuer, audience) when the error is `401` or `403`. Never print a token.
* Check the route's integration (e.g. VPC link status, target service, parameter mappings).
* Check the access logs and the 4xx, 5xx, and integration latency metrics.

Infra cause signals:
* No route matches the request (`404`).
* The authorizer rejects valid tokens (`401`, `403`).
* The integration can't reach its target (`503`, `504`).
