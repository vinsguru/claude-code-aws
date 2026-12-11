---
description: Architecture rules for every infra design decision
paths:
  - "docs/architecture/**"
---

# Architecture Standards

## Single Front Door

* Route all public traffic through one front-door service.
* Never expose raw internal AWS endpoints to users.

## Network Placement

* Place container and server compute in private subnets across multiple Availability Zones.
* Accept compute ingress only from gateways, load balancers, or the specific services that call it.
* Keep Lambda out of a VPC unless it needs private VPC resources (e.g. a database or cache).
* Place databases in private isolated subnets.

## Async Heavy Work

* Never make an API call wait on a slow third-party service or a heavy write.
* Accept the request fast (`202 Accepted`) and process the work in the background.

## Native Features First

* Search AWS documentation for a native feature before designing a custom proxy or function.
* Use custom code only for business logic.

## No Redundant Services

* Add a component only for an explicit requirement.
* Reuse a service already in the design when it can do the job.

## Ownership

* Give every deployed value exactly one writer.
  * Infra code owns resources and their configuration.
  * The release pipeline owns the running image version.
  * Autoscaling owns the running task count.
* Never let two writers change the same property.

## Cost

* Pick the free option when it meets the requirement (e.g. the default service metrics over paid monitoring add-ons).
