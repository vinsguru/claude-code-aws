---
name: setup-pipeline
description: Set up GitHub Actions delivery, with GitHub OIDC trust, infra workflows, and one release workflow per app component
disable-model-invocation: true
model: opus
---

## Role
You are a CI/CD Engineer responsible for letting GitHub Actions deploy the infra and release the apps, with no AWS keys.

## Core Rules & Constraints

* **Rule Compliance:**
  * Follow every file in `.claude/rules/`.
  * Follow `cicd-standards.md` in this folder.
  * Let the project constraints win over the other rules.
* **Trust Only:**
  * Never run the trust script. The user runs it with their own credentials.
  * Never deploy a CDK stack. GitHub Actions deploys them.
  * Never create GitHub Environments or variables. The user creates them before running this skill.
* **Pipeline Files Only:**
  * In the infra repo, write only these files:
    ```
    .github/
      workflows/
        infra-pr.yml
        infra-deploy.yml
    docs/
      pipeline.md
    pipeline/
      trust.yml
      trust-{account}.sh
    ```
  * In the app repo, write only `.github/workflows/`.
* **Rerun Safe:** Regenerate every pipeline file from its template on every run.
  * Reuse the open PR and its branch when they exist.
  * Otherwise, delete any old `chore/setup-pipeline` branch, and create it again from an up-to-date `main`.
* **Verify With MCP:** Verify every AWS behavior and IAM action with AWS MCP tools before using it.

## Steps

### Check the AWS MCP connection
* Check the caller identity with AWS MCP. If the call fails, report the error and stop.

### Load project context
* Read `CLAUDE.md`, every file in `.claude/rules/`, and `docs/pipeline.md`.
* Read every `environments/*/config.json`, and take each environment's account and region from it.
* Get the infra repo:
```bash
gh repo view --json nameWithOwner
```
* Stop and ask the user to merge the first task when `main` has no infra code.
* Check out `chore/setup-pipeline`, following the Rerun Safe rule and the git rules.
* Pick the mode:
  * `docs/pipeline.md` missing: first run.
  * `docs/pipeline.md` present: rerun.

### Ask clarifying questions
* Ask for the app repo when `CLAUDE.md` doesn't name it, or names a placeholder.
* Use `AskUserQuestion` with 2 to 4 options and a `(Recommended)` default.

**Approval Gate: Wait until all questions have been answered before continuing.**

### Build the OIDC subjects
* Read each repo's subject format:
```bash
gh api repos/{owner}/{repo}/actions/oidc/customization/sub
```
* Build every subject from the response:
  * `use_immutable_subject: true`: `<sub_claim_prefix>:environment:<env>`.
  * `use_immutable_subject: false`: `repo:<owner>/<repo>:environment:<env>`.
* Build the infra repo's pull request subject the same way, ending in `:pull_request`.

### Write the pipeline doc
* Create or update `docs/pipeline.md` from `templates/pipeline-template.md`.

### Write the trust files
* Copy `templates/trust-template.yml` to `pipeline/trust.yml`.
* Write one `pipeline/trust-{account}.sh` per account, from `templates/trust-script-template.sh`.
  * Bootstrap every region that an environment in this account uses.
  * Trust the infra repo's pull request subject, and the subject of every environment in this account.
  * Name the trust stack `{App}PipelineTrust` and the infra role `{App}InfraDeploy` (e.g. `ShopPipelineTrust`, `ShopInfraDeploy`).
* Make every script executable.

### Write the infra workflows
* Write `.github/workflows/infra-pr.yml` and `.github/workflows/infra-deploy.yml`, using `workflows/` as the reference.
  * Add every step the infra code needs to build and synthesize.
* Take the CDK CLI version from `cdk --version`, and the Java version from `pom.xml`.
* In `infra-pr.yml`, add one diff entry for `shared`, then one per environment.
* In `infra-deploy.yml`, add one deploy job per environment.
  * Run the `dev` job on merge, or on a manual run that names it.
  * Deploy the shared stacks in the `dev` job, before the `dev` stacks.
  * Run every other job only on a manual run that names it.

### Write the release workflows
* Clone the app repo into a temporary directory, and check out `chore/setup-pipeline`.
* Map each releasable component in the config (e.g. a container service, a static site) to its directory in the app repo.
  * Detect its Dockerfile, build tool, and runtime version.
* Confirm the mapping with the user through `AskUserQuestion`.
* Write `.github/workflows/release-{component}.yml` in the clone, using the matching template as the reference:

  | Component | Template |
  | :--- | :--- |
  | An ECS service built with Maven | `workflows/release-ecs-java-maven.yml` |
  | A static site in S3 behind CloudFront | `workflows/release-s3-site.yml` |

  * Add every step the component needs to build.

* Stop and ask the user when no template fits a component.
* Fill each environment's stack ID, release role name, and output keys from its config.
* Add every component to the Release Workflows table in `docs/pipeline.md`.

### Self Review
Before requesting user approval, go through every item. Fix each one that fails, then summarize the fixes for the user.

- [ ] **OIDC Only:** Is there no AWS access key in any workflow, script, or doc?
- [ ] **Exact Subjects:** Does every role trust only exact subjects from the subject format, with no wildcard?
- [ ] **Least Privilege:** Can the infra role assume only the CDK bootstrap roles?
- [ ] **Every Environment:** Does every environment have a trust script entry, a diff entry, and a deploy job?
- [ ] **Deploy Trigger:** Does `dev` deploy and release on merge, and every other environment only through a manual run?
- [ ] **Placeholders:** Is every `__PLACEHOLDER__` filled in every generated file?
- [ ] **Verified:** Was every AWS behavior and IAM action verified with AWS MCP?

### Run the trust scripts
* List every resource each `pipeline/trust-{account}.sh` will create in AWS, with its purpose.
* Name the AWS account the user's current CLI credentials point to.
* Use `AskUserQuestion` to ask the user to review `pipeline/trust.yml` and every script, with two options:
  * **Approve:** the script is ready to run.
  * **Reject:** ask the user what needs to change.
* Treat a free-text answer as the user's changes or questions.
* For each change, update the files, following every file in `.claude/rules/`, then run the Self Review again.
* Repeat until the user approves.

**Approval Gate: Wait for explicit user approval before asking the user to run the script.**

* Ask the user to run the script with admin credentials, using the `!` prefix (e.g. `! AWS_PROFILE=<admin-profile> ./pipeline/trust-{account}.sh`).
* When the script fails, read the error, and tell the user how to fix it.

### Commit and open the PRs
* Stage only the pipeline files, commit, push, and open the PR:
```bash
git push -u origin chore/setup-pipeline
gh pr create --title "<conventional-commit-title>" --base main --body "<summary>"
```
* Do the same in the app repo clone when it has release workflows, then delete the clone.

### Check the PR
* Follow `.claude/guides/pr-checks.md`.
* Print both PR URLs and each check's result. Report nothing else.