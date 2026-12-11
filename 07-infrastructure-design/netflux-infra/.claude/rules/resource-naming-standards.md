---
description: Resource Naming Standards for infra code
paths:
  - "src/**"
  - "environments/**"
  - "cdk.json"
---

# Resource Naming Standards

## Physical Names

* Set an explicit physical name on every resource, following `{App}{Env}{Component}` (e.g. `ShopDevDb`, `ShopDevCluster`).
* Let a resource type's own standards override this scheme.
* Let S3 bucket names auto-generate.

## Construct IDs

1. Format stack IDs as `{Domain}{Env}` (e.g. `DataDev`, `ComputeProd`). Never append `Stack`.
2. Format a standalone construct ID as `{App}{Resource}` (e.g. `ShopDb`, `ShopCluster`, `ShopVpc`).
3. Format a companion resource's construct ID as `{App}{Owner}{Type}` (e.g. `ShopDbCred`, `ShopDbSg`). Never use a bare `Sg` or `SecurityGroup`.
4. Format a per-component construct ID as `{App}{Component}{Type}` (e.g. `ShopOrderSg`, `ShopOrderTask`).
   * Read `{App}{Component}` from the component's entry in `environments/{env}/config.json` (e.g. `ShopOrder`).
   * Pick a short `{Type}` word for the resource (e.g. `Sg`, `Task`, `Svc`, `Logs`, `Deploy`).
   * Use the same `{Type}` word across every component (e.g. `ShopOrderTask` and `ShopShippingTask`, never `ShopShippingTaskDef`).
   * Use PascalCase only. Drop `_` and `-` (e.g. `ShopDbSg`, not `ShopDb_Sg`).
5. Never append an engine, product, or service name (e.g. `Postgres`, `Instance`, `S3`, `Ecs`). Use the `{Type}` suffix instead.
6. Never include `Dev`, `Staging`, or `Prod` in a child construct ID.

| Category | Resource | Stack ID | Construct ID |
| :--- | :--- | :--- | :--- |
| **Database** | RDS Instance | `DataDev` | `ShopDb` |
| **Database** | Credentials Secret | `DataDev` | `ShopDbCred` |
| **Database** | Security Group | `DataDev` | `ShopDbSg` |
| **Compute** | ECS Cluster | `ComputeDev` | `ShopCluster` |
| **Network** | Security Group (one per component) | `NetworkDev` | `ShopOrderSg`, `ShopShippingSg` |
| **Compute** | ECS Task Definition (one per component) | `OrderDev`, `ShippingDev` | `ShopOrderTask`, `ShopShippingTask` |
| **Compute** | ECS Service (one per component) | `OrderDev`, `ShippingDev` | `ShopOrderSvc`, `ShopShippingSvc` |
| **Storage** | S3 Bucket | `StorageDev` | `ShopUploads` |
| **Auth** | Cognito User Pool | `AuthDev` | `ShopUsers` |
| **Auth** | App Client | `AuthDev` | `ShopUsersClient` |

## Component IDs in Config

* Add one field per construct the project creates for a component. The keys below are illustrative.

```json
{
  "components": [
    {
      "name": "order-service",
      "securityGroupConstructId": "ShopOrderSg",
      "taskConstructId": "ShopOrderTask",
      "serviceConstructId": "ShopOrderSvc",
      "deployConstructId": "ShopOrderDeploy"
    }
  ]
}
```

```java
public record ComponentConfig(String name,
                              String securityGroupConstructId,
                              String taskConstructId,
                              String serviceConstructId,
                              String deployConstructId) {
}
```
