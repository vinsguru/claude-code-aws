# ECS Fargate: Service

Applies to: every Fargate service.

## Cloud Map Records

* **`A` only:** Use the L2 as is (`dnsRecordType = DnsRecordType.A`, via `cloudMapOptions` or `namespace.createService`).
* **`SRV` only, or `A` and `SRV` together:**
  * Create the Cloud Map service with `dnsRecordType = DnsRecordType.SRV`, even in the `A` and `SRV` case. `FargateService.associateCloudMapService` reads this constructor-time value, and a later `addPropertyOverride` can't change what it sees.
  * Never call `namespace.createService(...)`. It places the new `Service` in the stack that owns `namespace`, not the calling stack.
  * Construct the service directly in the compute stack: `new Service(this, id, ServiceProps.builder().namespace(namespace).dnsRecordType(DnsRecordType.SRV).name(component.name()).build())`.
  * Override `DnsConfig.DnsRecords` on the service's default child `CfnService` with the exact record types the service needs (`SRV` alone, or `SRV` and `A`).
  * Treat this pattern as a sanctioned exception to the L1 restriction.

## First Deploy Without an Image

* Add a `CfnCondition` that is true when the tag equals `none`.
* Override `DesiredCount` on the default child `CfnService` to `Fn::If(condition, 0, AWS::NoValue)`.
* Override `MinCapacity` on the scalable target's `CfnScalableTarget` to `Fn::If(condition, 0, <config min capacity>)`.
* Treat these overrides as a sanctioned exception to the L1 restriction.
