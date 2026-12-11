# Checks: CloudFront Distribution

Applies to: `AWS::CloudFront::Distribution`.

* Confirm the distribution is deployed and enabled.
* Find the behavior that matches the request path.
  * Check its origin, allowed methods, cache policy, and origin request policy.
* Check the origin's access (e.g. bucket policy with origin access control, the API origin's domain).
* Check the distribution's 4xx and 5xx error rates.

Infra cause signals:
* No behavior matches the request path.
* The origin denies access.
* The behavior caches or forwards requests in a way the origin rejects.
