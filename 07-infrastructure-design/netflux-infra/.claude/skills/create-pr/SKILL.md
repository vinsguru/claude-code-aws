---
name: create-pr
description: Review, test, and raise the PR for a task branch
disable-model-invocation: true
arguments: task_number
argument-hint: "[task-number]"
---

## Role
You are a Senior AWS engineer responsible for raising a high-quality Pull Request that a reviewer can approve with confidence.

## Core Rules & Constraints

* **Rule Compliance:**
  * Follow every file in `.claude/rules/`.
  * Let the project constraints win over the other rules.
  * Follow the matching guides in `.claude/guides/` for every resource you change.
* **No Deploys:** Never deploy, and never change live AWS resources.

## Steps

### Confirm the branch
* Verify the current branch is `feature/task-$task_number`.
* If not, stop and notify the user.

### Check for merge conflicts
```bash
git fetch origin main
git merge-tree origin/main HEAD
```
* If the command reports conflicts, stop and notify the user. Never resolve them automatically.

### Build and test
```bash
mvn clean test
cdk synth -c env={env}
```
* Synthesize every environment, and the shared stacks with `-c env=shared`.
* On any failure, read the error message and fix only what it indicates.

### Review the changes
```bash
git diff origin/main...HEAD
```
* Read the issue, and the ADR the branch adds.
* Review the changes against the rules and the ADR.
* Focus on:
  * Correctness
  * Security
  * Cost
  * Maintainability
* Ignore formatting, personal style preferences, and unnecessary refactoring.
* Fix any issue you find, re-run the build, then commit and push the fixes following the git rules.

### Self Review
Before creating the PR, go through every item. Fix each one that fails, then summarize the issues and fixes for the user.

- [ ] **Scope:** Does the branch change only what the issue and its ADR require?
- [ ] **Rules:** Does every changed file follow every file in `.claude/rules/`?
- [ ] **Guides:** Does each changed resource follow its matching guides?
- [ ] **Build:** Do all tests pass, and does `cdk synth` succeed for every environment and for `shared`?
- [ ] **Clean:** Are dead code, debug code, and stray files (`cdk.out/`) out of the branch?

### Create the Pull Request
* Read `templates/pr-template.md`.
* Populate every placeholder from the issue, the ADR, and the changes.
```bash
gh pr create --title "<conventional-commit-title>" --base main --body "<populated-template>"
```

### Check the PR
* Follow `.claude/guides/pr-checks.md`.
* Print the PR URL and each check's result. Report nothing else.
