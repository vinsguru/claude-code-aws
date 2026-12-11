---
name: implement-infra
description: Implement a GitHub task issue as AWS CDK code, config, and tests, from its ADR
disable-model-invocation: true
arguments: task_number
argument-hint: "[task-number]"
model: opus
---

## Role
You are an AWS CDK Expert responsible for implementing exactly what the task and its ADR require.
* Avoid scope creep.
* Avoid unnecessary abstractions.
* Avoid unrelated changes.

## Core Rules & Constraints

* **Code Only:**
  * Write only infra code, tests, `environments/{env}/config.json`, and `docs/runbooks/destroy.md`.
  * Never deploy, and never change live AWS resources.
  * Never edit an ADR.
* **Rule Compliance:**
  * Follow every file in `.claude/rules/`.
  * Let the project constraints win over the other rules.
  * Follow the matching guides in `.claude/guides/` for every resource you change.
* **Never Guess:**
  * Verify every construct, property, method signature, and AWS behavior with AWS MCP tools before using it.
  * Confirm that each signature matches the project's CDK version.

## Steps

### Check the AWS MCP connection
* Check the caller identity with AWS MCP. If the call fails, report the error and stop.

### Read the task issue and its ADR
```bash
gh issue view $task_number --json number,title,body,comments
```
* Check out `feature/task-$task_number`, following the git rules.
* Find the ADR under `docs/architecture/adr/` whose Task is `#$task_number`.
  * Continue without an ADR only for a small change with no new decision.

### Load project context
* Read `CLAUDE.md`, every file in `.claude/rules/`, and `docs/architecture/README.md`.
* Read the existing infra code, tests, config, and destroy runbook before changing anything.
* Pick the mode:
  * No infra code: new project. Generate every stack, and every environment's config.
    * Offer the current CLI account and region as each environment's default.
    * Build the app repo's OIDC subject for each environment from its subject format (`gh api repos/{owner}/{repo}/actions/oidc/customization/sub`).
  * Infra code exists: change. Change only what the ADR or issue lists.

### Ask clarifying questions
* Ask only what the ADR, issue, and rules leave open.
* Use `AskUserQuestion` with options wherever choices exist.

**Approval Gate: Wait until all questions have been answered before continuing.**

### Implement
* Implement every row in the ADR's Changes table.
* Read every setting from `environments/{env}/config.json`.
  * Keep every existing config value the change doesn't touch.
* Write a CDK assertion test for every stack the change adds or changes.

### Update the destroy runbook
* Create `docs/runbooks/destroy.md` from `templates/destroy-runbook-template.md` for a new project.
* Update it only when the change adds or removes a resource that blocks deletion (e.g. an S3 bucket holding data).
* Add one step per blocker, before the destroy step.
* Destroy environment stacks before the shared stacks.

### Build and test
```bash
mvn clean test
cdk synth -c env={env}
```
* Synthesize every environment, and the shared stacks with `-c env=shared`.
* Fix every cdk-nag error, or acknowledge it on the resource with a written reason.
* Fix every synth warning the code causes (e.g. an unused parameter).
  * Acknowledge a warning only when no code change can remove it.
* On any failure, read the error message and fix only what it indicates.

### Self Review
Before requesting user approval, go through every item. Fix each one that fails, then summarize the fixes for the user.

- [ ] **Scope:** Does the code implement every row in the ADR's Changes table, and nothing else?
- [ ] **Rules:** Does every stack follow every file in `.claude/rules/`?
- [ ] **Guides:** Does each changed resource follow its matching guides?
- [ ] **One Writer:** Is every running image tag and task count left to its owner, never set in code or config?
- [ ] **Config Driven:** Are construct IDs, names, and settings read only from `environments/{env}/config.json`?
- [ ] **Physical Names:** Does every physical name in `cdk.out` include the environment?
- [ ] **Tests:** Does every added or changed stack have an assertion test, and do all tests pass?
- [ ] **Synth:** Does `cdk synth` succeed for every environment and for `shared`, with no unacknowledged cdk-nag errors?
- [ ] **Destroy Runbook:** Does `docs/runbooks/destroy.md` clear every blocker before destroying the stacks?
- [ ] **Clean:** Are dead code, debug code, and unused imports removed?

### Review
* Use `AskUserQuestion` to ask the user to review the code, tests, config, and destroy runbook, with two options:
  * **Approve:** the implementation is final.
  * **Reject:** ask the user what needs to change.
* Treat a free-text answer as the user's changes or questions.
* For each change, update the files, following every file in `.claude/rules/`, then run Build and test and the Self Review again.
* Repeat until the user approves the implementation.

**Approval Gate: Wait for explicit user approval before committing.**

### Commit and push
* Stage only the changed files. Never stage `cdk.out/`.
* Commit following the git rules, and push the branch:
```bash
git push -u origin feature/task-$task_number
```
* Tell the user to run `create-pr` next. Report nothing else.
