# [[App name]] Architecture

[[One sentence on how the system runs on AWS.]]

**Tech:** [[Core services, comma separated, e.g. CloudFront, API Gateway, ECS Fargate, RDS PostgreSQL]]

[Overview](#overview) · [Network](#network) · [Compute](#compute) · [Data](#data) · [Observability](#observability) · [Components](#components) · [Configuration](#configuration) · [Cost](#cost) · [Assumptions](#assumptions) · [Decisions](#decisions)

## Overview

[[One sentence on what this diagram shows.]]

```mermaid
flowchart LR
  [[User, then subgraphs "Edge & Delivery", "API & Auth", "VPC (Private Subnets)"]]

  [[classDef block from the diagram rules]]
```

Layers: [Network](#network) · [Compute](#compute) · [Data](#data) · [Observability](#observability)

## Network

[[One sentence on what this diagram shows.]]

```mermaid
flowchart TB
  [[VPC, subnet tiers, NAT gateways, and what runs in each subnet]]
```

## Compute

[[One sentence on what this diagram shows.]]

```mermaid
flowchart LR
  [[API routes, authorizers, cluster, services, service discovery, and who calls whom]]
```

## Data

[[One sentence on what this diagram shows.]]

```mermaid
flowchart LR
  [[Databases, caches, storage, secrets, and which service uses each]]
```

## Observability

[[One sentence on what this diagram shows.]]

```mermaid
flowchart LR
  [[Which component sends logs, metrics, or traces, and to where]]
```

## Components

### [[Tier, e.g. Edge & Delivery]]

* **[[Component]]:** [[Why it was picked, plus its security and cost highlights.]]

## Configuration

### [[Component]]

| Name | Type | Value / Secret Reference |
| :--- | :--- | :--- |
| [[Env var]] | [[secret / environment]] | [[Role-based reference, e.g. <order-service DB secret> → password]] |

## Cost

Assumptions: [[one environment, plus any other assumptions used]].

### Always-On (per month)

| Component | Cost (USD) | Basis |
| :--- | :--- | :--- |
| [[Component]] | [[amount]] | [[price x usage]] |
| **Total** | [[amount]] | |

### Usage-Based

| Component | Unit | Cost (USD) | Basis |
| :--- | :--- | :--- | :--- |
| [[Component]] | [[per 1M requests / per GB]] | [[amount]] | [[price x usage]] |

## Assumptions

* [[Trade-off the reviewer must confirm.]]

## Decisions

| ADR | Title |
| :--- | :--- |
| [[NNN]] | [[Title, linked to adr/NNN-name.md]] |
