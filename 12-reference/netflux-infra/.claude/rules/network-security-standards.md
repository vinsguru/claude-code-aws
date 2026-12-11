---
description: Network Security Standards for infra code
paths:
  - "src/**"
  - "environments/**"
  - "cdk.json"
---

# Network Security Standards

Applies to every security group: compute components, gateways and links, and stateful resources such as databases.

## Security Group Placement

* **Callers Live Upstream:** Create security groups for compute components, and for any gateway or link that calls them, in the network stack.
  * Add the rules between them in the same stack (e.g. component A allowed to call component B).
  * Read the component list from `environments/{env}/config.json`.
* **Service Stacks Import by ID:** Publish each compute group's ID as an SSM parameter in the network stack.
  * Import it in the service stack with `SecurityGroup.fromSecurityGroupId`, with `mutable` set to `false`, so every rule stays in the network stack.
* **Resources Own Their Group:** Create a stateful resource's group (e.g. database, cache) in the stack that owns the resource.
  * Add its ingress rules from upstream groups in that same stack.
* **One Direction Only:** Add a rule only for a group from a stack you already depend on.
  * Never add a rule in an upstream stack that references a downstream stack's group. It creates a cyclic stack dependency.
* **Mutual Rules:** Create both groups and both rules in the same stack when two groups need rules to each other.

## Subnet Placement and Naming

* **Private Subnets:**
  * Run every compute task in a `PRIVATE_WITH_EGRESS` or `PRIVATE_ISOLATED` subnet.
  * Never set `assignPublicIp = true`.
* **Subnet Group Names:** Use `App` (compute), `Db` (database), or `Public` as the component part of the physical name.

## Security Group Rules

* **No Default Group:** Never use the VPC's default security group.
  * Create a dedicated group per resource, with explicit inbound rules and default (allow-all) outbound.
* **Least Privilege:** Allow inbound traffic only from necessary sources (e.g. the API Gateway or ALB security group, specific peer security groups).
* **Description Charset:** Restrict `addIngressRule` and `addEgressRule` descriptions to `a-zA-Z0-9. _-:/()#,@[]+=&;{}!$*`.
  * EC2 rejects any other character at deploy time.
  * Write `"X to Y"`, never `"X -> Y"`.
