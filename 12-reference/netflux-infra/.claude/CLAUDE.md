# Netflux Infrastructure

## Project Overview
The AWS infrastructure for Netflux, a movie app with 4 components:
* frontend (static site)
* movie-service
* user-service
* recommendation-service

## Application Repository
* The services and the frontend live in a separate monorepo: [netflux-app](https://github.com/<owner>/netflux-app.git).
* This repo owns every AWS resource.
* The app repo only:
  * builds the app.
  * releases new versions of the app.

## Tech Stack
* AWS CDK in Java 25, built with Maven.
* **Root Package:** `com.vinsguru.netflux`
* **Dependencies:**
  * `software.amazon.awscdk:aws-cdk-lib`: `2.269.0`
  * `software.constructs:constructs`: `10.8.1`
  * `io.github.cdklabs:cdknag`: `3.0.2`
  * `tools.jackson.core:jackson-databind`: `3.2.0`
* **Test Dependencies:**
  * `org.junit.jupiter:junit-jupiter`: `5.11.4`

## Layout

```
docs/
  architecture/
    README.md          # Mermaid diagrams, components, decision index
    adr/               # numbered decisions
  pipeline.md          # repos, environments, roles, OIDC subjects, release workflows
  runbooks/
    destroy.md         # steps to destroy the stacks
environments/
  {env}/
    config.json        # settings for one environment
pipeline/
  trust.yml            # GitHub OIDC trust and the infra deploy role
  trust-{account}.sh   # sets up the trust in one AWS account
src/                   # CDK code
tmp/                   # review fix plans, never committed
```

## Rules
* Follow every file in `.claude/rules/`.
* `.claude/rules/project-constraints.md` wins over the other rules.
