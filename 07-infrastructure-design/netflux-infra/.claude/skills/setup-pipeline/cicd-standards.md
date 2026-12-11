# CI/CD Standards

## Trust

* Authenticate every workflow with GitHub OIDC. Never store an AWS access key in GitHub.
* Trust only exact OIDC subjects, built from the repo's subject format. Never use a wildcard subject.
* Let the infra role assume only the CDK bootstrap roles. The CloudFormation execution role does the deploy.

## Workflows

* Deploy and release only from `main`.
* Deploy and release `dev` on merge. Deploy and release every other environment only through a manual run.
* Build each image once, in the `dev` release. Release that same image to every other environment.
* Pin every action to a major version, and the CDK CLI to an exact version.
* Grant each workflow only the permissions it uses (e.g. `id-token: write`, `contents: read`).
* Give every deploy and release job a concurrency group per environment, with `cancel-in-progress: false`.
* Tag every image with its commit SHA. Never use `latest`.
