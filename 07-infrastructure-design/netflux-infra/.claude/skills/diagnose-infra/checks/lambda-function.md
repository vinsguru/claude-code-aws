# Checks: Lambda Function

Applies to: `AWS::Lambda::Function`.

* Check the error, throttle, and duration metrics.
* Compare the duration with the configured timeout.
* Check concurrency limits.
* Confirm the environment variables and the execution role's permissions match what the function calls.
* Check the VPC configuration when the function reaches private resources.
* Read the function's logs around the failure.

Infra cause signals:
* Throttles, or timeouts at the configured limit.
* `AccessDenied` errors from the execution role.
* Network timeouts to private resources.

App cause signals:
* Exceptions or stack traces from application code in the logs.
