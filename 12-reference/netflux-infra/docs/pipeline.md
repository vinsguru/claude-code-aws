# Pipeline

## Repositories

| Purpose | Repository |
| :--- | :--- |
| Infra | [<owner>/netflux-infra](https://github.com/<owner>/netflux-infra) |
| App | [<owner>/netflux-app](https://github.com/<owner>/netflux-app) |

## Environments

Merging deploys `dev`. Other environments deploy through a manual run, when needed.

| Environment | Account | Region | Infra Role ARN |
| :--- | :--- | :--- | :--- |
| dev | 111122223333 | us-west-2 | `arn:aws:iam::111122223333:role/NetfluxInfraDeploy` |

The shared stacks (`-c env=shared`) deploy in the `dev` job, before the `dev` stacks, to the same account and region.

## Trust

`pipeline/trust-111122223333.sh` bootstraps CDK in `us-west-2` and deploys the `NetfluxPipelineTrust` stack from `pipeline/trust.yml`. That stack holds the GitHub OIDC provider and the `NetfluxInfraDeploy` role, which can assume only the CDK bootstrap roles. Run it with admin credentials:

```bash
AWS_PROFILE=<admin-profile> ./pipeline/trust-111122223333.sh
```

## OIDC Subjects

| Repository | Used By | Subject |
| :--- | :--- | :--- |
| <owner>/netflux-infra | Pull requests | `repo:<owner>@<owner-id>/netflux-infra@<infra-repo-id>:pull_request` |
| <owner>/netflux-infra | dev | `repo:<owner>@<owner-id>/netflux-infra@<infra-repo-id>:environment:dev` |
| <owner>/netflux-app | dev | `repo:<owner>@<owner-id>/netflux-app@<app-repo-id>:environment:dev` |

## Release Workflows

The workflows live in the app repo. A push to `main` builds and releases to `dev`. A manual run releases a commit that `dev` already built to the environment it names.

| Component | Directory | Workflow | Release Role Name |
| :--- | :--- | :--- | :--- |
| frontend | `frontend` | `release-frontend.yml` | `NetfluxDevSiteRelease` |
| movie-service | `movie-service` | `release-movie-service.yml` | `NetfluxDevMovieRelease` |
| user-service | `user-service` | `release-user-service.yml` | `NetfluxDevUserRelease` |
| recommendation-service | `recommendation-service` | `release-recommendation-service.yml` | `NetfluxDevRecommendationRelease` |
