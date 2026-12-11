---
description: Resource Lifecycle Standards for infra code
paths:
  - "src/**"
  - "environments/**"
  - "cdk.json"
---

# Resource Lifecycle Standards

Applies to every stack and every resource, at every construct level.

## Tagging

* Tag every stack with `Environment` (the environment name from config) and `ManagedBy`.

```java
public class StorageStack extends Stack {
    public StorageStack(final Construct scope, final String id, final StackProps props, final AppConfig config) {
        super(scope, id, props);

        Tags.of(this).add("Environment", config.environment());
        Tags.of(this).add("ManagedBy", "AWS-CDK-Java");
    }
}
```

## Removal Policy and Deletion Protection

* **Removal Policy:** Set removal policy `DESTROY` and turn deletion protection off, explicitly, on every stateful resource (e.g. database, S3 bucket, log group, secret), in every environment.
  * Never rely on CDK's per-resource defaults.
* **No Auto-Emptying:** Never use `autoDeleteObjects` or similar auto-empty options.
  * Add a step to `docs/runbooks/destroy.md` that empties each resource holding data (e.g. an S3 bucket).
* **Database Backups:** Keep no database snapshots.
  * Set backup retention to 0 days on every `DatabaseInstance`.
  * Set `deleteAutomatedBackups(true)`.
* **Database Secrets:** Call `.applyRemovalPolicy(RemovalPolicy.DESTROY)` on every `DatabaseSecret` after construction. `DatabaseSecretProps` has no `removalPolicy` field.

## Encryption at Rest

* **RDS Encryption:** Set `storageEncrypted(true)` explicitly on every `DatabaseInstance`. CDK doesn't enable it by default.