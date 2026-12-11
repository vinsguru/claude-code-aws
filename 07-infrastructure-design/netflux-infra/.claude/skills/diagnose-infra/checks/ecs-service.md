# Checks: ECS Service

Applies to: `AWS::ECS::Service`.

* Compare the running count with the desired count.
* Read the service's recent events.
* Read stopped tasks' stop reasons and container exit codes.
* Check container and service discovery health checks.
* Confirm every secret and parameter the task definition binds exists, with the expected keys. Never read their values.
* Check the security groups allow the caller on the container port.
* Check the task can reach its dependencies (e.g. database, other services).
* Check CPU and memory for saturation or out-of-memory kills.
* Read the app container's logs around the failure.
* When the service is traced, read its traces and its latency per operation and per dependency.

Infra cause signals:
* No running tasks, or tasks that keep stopping.
* Image pull, secret resolution, or permission errors.
* Out-of-memory kills or CPU saturation.
* Blocked network paths or failing health checks with a healthy app.

App cause signals:
* Healthy tasks, with exceptions or stack traces from application code in the logs.
* Healthy tasks, with traces showing where the time goes inside the app or its calls.
