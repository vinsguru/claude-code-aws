# Pipeline

## Repositories

| Purpose | Repository |
| :--- | :--- |
| Infra | [[owner/repo]] |
| App | [[owner/repo]] |

## Environments

Merging deploys `dev`. Other environments deploy through a manual run, when needed.

| Environment | Account | Region | Infra Role ARN |
| :--- | :--- | :--- | :--- |
| [[env]] | [[account ID]] | [[region]] | [[arn:aws:iam::<account>:role/<App>InfraDeploy]] |

## OIDC Subjects

| Repository | Used By | Subject |
| :--- | :--- | :--- |
| [[owner/repo]] | [[Pull requests, or environment name]] | [[exact sub claim]] |

## Release Workflows

| Component | Directory | Workflow | Release Role Name |
| :--- | :--- | :--- | :--- |
| [[component]] | [[path in the app repo]] | [[release-component.yml]] | [[role name from config]] |
