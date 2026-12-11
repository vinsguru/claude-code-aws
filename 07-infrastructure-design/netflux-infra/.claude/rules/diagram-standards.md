---
description: Mermaid diagram rules for architecture docs
paths:
  - "docs/architecture/**"
---

# Diagram Standards

## Format

* Write every diagram as a Mermaid code block in Markdown.
* Use only diagram types GitHub renders: `flowchart`, `sequenceDiagram`, and `stateDiagram-v2`.
* Never use `click` links or HTML in labels. GitHub doesn't render them.

## Diagrams

* Pick the diagram set by complexity:
  * Simple (e.g. static site, serverless API with one function): one Overview diagram.
  * Complex (e.g. containers, multi-tier VPC, database): one diagram per layer.
* Never put every layer into one diagram.

| Layer | Mermaid type | Shows |
| :--- | :--- | :--- |
| Overview | `flowchart` | The request path only, with subgraphs `Edge & Delivery`, `API & Auth`, and `VPC (Private Subnets)` |
| Network | `flowchart` | VPC, subnet tiers, NAT gateways, and what runs in each subnet |
| Compute | `flowchart` | API routes, authorizers, cluster, services, service discovery, and who calls whom |
| Data | `flowchart` | Databases, caches, storage, secrets, and which service uses each |
| Observability | `flowchart` | Which component sends logs, metrics, or traces, and to where |

* Add the Observability layer only when the design includes logs, metrics, traces, or alarms.
* Give each layer its own section, with one sentence on what it shows.
* Link every layer from the Overview section with a heading link (e.g. `[Network](#network)`).
* Add a `sequenceDiagram` for a release or failure flow when the design defines one (e.g. deploy, rollback, alarm).
* Add a `stateDiagram-v2` when a component has a lifecycle the design depends on.

## Content

* Show in each layer only what its row in the table lists.
* Group related endpoints into one compute node. Never draw one node per endpoint.
* Leave out plumbing: image registries, internet gateways, DNS records, security groups, standby replicas, and certificates.
* Leave observability (e.g. logs, metrics, traces, dashboards, alarms) out of every layer except Observability.
* Draw an edge only for a real request or data flow.
* Draw one edge to a subgraph when a node connects to every node in it (e.g. `APIGW -->|VPC link| Services`).
* Keep edge and transition labels to one or two words.
* Never draw a self-transition. State it in the sentence above the diagram.
* Use the standard AWS service name in every node label. Never coin a term.
* Keep labels short. Move ports, sizes, and settings to the component notes.

## Colors

* Color every AWS node with `classDef` by its AWS category:

```text
classDef compute    fill:#ED7100,stroke:#232F3E,color:#fff
classDef storage    fill:#7AA116,stroke:#232F3E,color:#fff
classDef database   fill:#C925D1,stroke:#232F3E,color:#fff
classDef network    fill:#8C4FFF,stroke:#232F3E,color:#fff
classDef security   fill:#DD344C,stroke:#232F3E,color:#fff
classDef integration fill:#E7157B,stroke:#232F3E,color:#fff
classDef external   fill:#FFFFFF,stroke:#232F3E,color:#232F3E
```

* Use `external` for users, browsers, and third-party systems.
* Paste the same `classDef` block into every flowchart.
