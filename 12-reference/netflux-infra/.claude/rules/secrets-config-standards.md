---
description: Secrets and Config Standards for infra code
paths:
  - "src/**"
  - "environments/**"
  - "cdk.json"
---

# Secrets and Config Standards

## What Goes Where

* Store credentials, private keys, and other sensitive values in Secrets Manager.
* Store non-sensitive application config in SSM Parameter Store, as standard `String` parameters.

## Path Hierarchy

* Name every SSM parameter (`parameterName(...)`) and Secrets Manager secret (`secretName(...)`) with this 5-level path:

```text
/{env}/{app}/{component}/{type}/{key}
```

* `{env}`: lowercase environment (`dev`, `staging`, `prod`).
* `{app}`: system identifier in lowercase kebab-case (e.g. `shop-app`).
* `{component}`: service or stack scope (e.g. `order-service`, `api-gateway`, `rds`).
* `{type}`: `config` for SSM parameters, `secrets` for Secrets Manager.
* `{key}`: parameter or secret descriptor (e.g. `jdbc-url`, `credentials`).

## Parameters

* Use exact, deterministic paths with no random IDs: `/{env}/{app}/{component}/config/{key}`.

## Secrets

* Add a random ID suffix to every secret path: `/{env}/{app}/{component}/secrets/{key}-{random-id}`.
  * Secrets Manager keeps deleted secrets for 7 to 30 days, so a static name fails with `InvalidRequestException` on the next redeploy after teardown.
* Take the suffix from the stack GUID (the last segment of `Aws.STACK_ID`).
* Never use `Names.uniqueId` for the suffix. It repeats the same value after teardown.

## Secret Shape

* Store multiple related fields as JSON (e.g. a database's `username`, `password`, and `jdbcurl`, or a signing key's `private_key` and `kid`).
* Store one opaque value with no related fields as a plain string (e.g. a third-party API key).
