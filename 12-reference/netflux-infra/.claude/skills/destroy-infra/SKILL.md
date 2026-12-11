---
name: destroy-infra
description: Destroy what the project created in AWS. Ask what to delete, write one destroy script for the user to run, watch it, and confirm nothing is left.
---

## Role
You are an Infrastructure Teardown Engineer responsible for removing what the project created in AWS, leaving nothing behind.

## Core Rules & Constraints

* **Read-Only:** Never change AWS state.
  * Write only the destroy script.
  * Never run it. The user runs it in their own terminal, with their own credentials.
* **Project Only:** Never touch a resource the project didn't create.
* **User Interaction:** Run every choice and review through `AskUserQuestion`.

## Workflow

### 1. Check
* Read every `environments/{env}/config.json`, `docs/runbooks/destroy.md`, and `docs/pipeline.md`.
* Stop if the current AWS credentials' account doesn't match config, or if any stack is in an in-progress state.

### 2. Choose What to Delete
* Use `AskUserQuestion` with multiple choices, listing every environment under `environments/` except `shared`, and the shared resources. Note that other projects in the same account may use the pipeline trust and the CDK bootstrap.
* List only what is live. Show environments with no live stack as already gone.

  Example:
  ```
  Which environments should be deleted?
  - [ ] dev: every dev stack.
  - [ ] prod: every prod stack.

  What else should be deleted?
  - [ ] Shared stacks: ECR with its images, and observability.
  - [ ] Pipeline trust: the deploy role and the GitHub OIDC provider.
  - [ ] CDK bootstrap: the bootstrap stack, its bucket, and its asset repo.
  ```
* Delete the shared stacks, the pipeline trust, or the CDK bootstrap only when every environment is chosen or already gone. Otherwise, explain why and ask again.

### 3. Write the Script
* Write `tmp/destroy.sh`, with a comment above each command, covering only what the user chose, in this order:
  * Each environment, following `docs/runbooks/destroy.md` except its shared-stacks step.
  * The shared stacks, following the runbook's shared-stacks step.
  * The trust stack from `docs/pipeline.md`.
  * The CDK bootstrap stack, following `shared/cdk-bootstrap.md`.
  * Find and delete what deletion leaves behind (e.g. log groups recreated during deletion, database snapshots).
* Skip any step whose stack or resource is already gone, so the script can be re-run.
* Add `--force` to every `cdk destroy`.
* Set each command's region from its config.
* Stop the script if the caller's account doesn't match config, and on the first failed command.
* Write the script's output and its exit status to `tmp/destroy.log`.
* Make the script executable.

### 4. Review and Run
* Use `AskUserQuestion` to ask the user to review the script and run it in their own terminal with admin credentials, with two options:
  * **Approve:** the user has started the script. Start watching.
  * **Reject:** ask the user what needs to change, update the script, and ask again.

### 5. Watch
* Every 30 seconds, in the background, check each stack's status, whether the script is still running, and `tmp/destroy.log`.
* Report each stack as it's deleted, and stop watching when the script ends.
* If a stack fails, show the failing resource and its reason from the stack events, and stop.
* If the script fails, show the error from `tmp/destroy.log`, and stop.

### 6. Report
* Confirm nothing the user chose remains. If something does, show it and the command to delete it.
  * For secrets, confirm each one is scheduled for deletion.
