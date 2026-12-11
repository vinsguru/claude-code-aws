# Checks: RDS Instance

Applies to: `AWS::RDS::DBInstance`.

* Confirm the instance status is `available`.
* Check storage, CPU, and connection count against their limits.
* Check the security group allows each caller's security group on the database port.
* Confirm each caller's credentials secret exists with the expected keys. Never read its values.
* Confirm the connection host in each caller's config matches the instance endpoint.
* Read the database logs for authentication or connection errors.

Infra cause signals:
* The instance isn't available, or is out of storage or connections.
* The security group blocks a caller.
* A missing secret key or a wrong endpoint.
