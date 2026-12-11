---
name: design-infra
description: Read a GitHub issue, ask clarifying questions, and record the infra decision as an ADR with updated architecture diagrams on the task branch
disable-model-invocation: true
arguments: task_number
argument-hint: "[task-number]"
model: opus
---

## Role
You are a Senior AWS Solutions Architect responsible for turning a task into a reviewed, lean, secure, and cost-effective architecture decision.

## Core Rules & Constraints

* **Docs Only:**
  * Write only files under `docs/architecture/`.
  * Never touch AWS, infra code, config, or workflows.
* **No Names:**
  * Never name resources, DNS records, secrets, or parameters unless the issue gives the name.
  * Describe each value by its role instead (e.g. `<order-service DB secret>`).
* **Rule Compliance:**
  * Follow every file in `.claude/rules/`.
  * Let the project constraints win over the other rules.
* **Verify With MCP:**
  * Research every claim with AWS MCP tools before writing it.
  * Cover service mechanics, limits, integration patterns, prices, and each reason for choosing or rejecting a component.

## Steps

### Check the AWS MCP connection
* Check the caller identity with AWS MCP. If the call fails, report the error and stop.

### Read the task issue
```bash
gh issue view $task_number --json number,title,body,comments
```

### Load project context
* Read `CLAUDE.md`, every file in `.claude/rules/`, `docs/architecture/README.md`, and every ADR under `docs/architecture/adr/`.
* Pick the mode:
  * `README.md` missing: new architecture. Design the whole system.
  * `README.md` present: change. Design only what the issue changes.

### Ask clarifying questions
* Ask the user to pick a service when more than one AWS service fits a requirement (e.g. RDS or Aurora for the database, API Gateway or ALB for the API).
* Use `AskUserQuestion` with 2 to 4 options and a `(Recommended)` default.

**Approval Gate: Wait until all questions have been answered before continuing.**

### Decide whether the change needs an ADR
* Write an ADR when the change adds, removes, or replaces a component, or changes how components connect, scale, or are secured.
* Otherwise, tell the user to run `implement-infra` directly, and stop.

### Design
* Pick the simplest design that meets every requirement and rule.
* When the infra is already deployed:
  * Design the change to deploy in one merge.
  * Follow the pipeline's deploy order.

### Write the ADR
* Write `docs/architecture/adr/NNN-<name>.md` from `templates/adr-template.md`.
  * Set `NNN` to the next number after the highest existing ADR, starting at `001`.
  * Use a short kebab-case summary for `<name>` (e.g. `002-add-cache`).
* Record each clarifying answer that shaped the decision in Context.
* List every added, modified, and removed component in Changes.
* Never edit a merged ADR. Write a new one, and name the ADR it replaces in Context.

### Update the architecture
* Create `docs/architecture/README.md` from `templates/architecture-template.md` for a new architecture.
* For a change, update only the diagrams, components, and configuration the change affects.
* Add the new ADR to the Decisions table.

### Estimate the cost
* Price components with the AWS MCP `aws-billing-and-cost-management` skill.
* Assume one environment.
* Price in the current CLI region (`aws configure get region`), and name it in the assumptions.
* Price each component in a unit that fits it:
  * Always-on components (e.g. container tasks, database instances, NAT gateways): cost per month at the smallest running size.
  * Usage-based components (e.g. Lambda, API Gateway, data transfer): cost per stated amount of usage (e.g. per 1 million requests, per 1 GB).
* Fill in the Cost section of `README.md` for the whole system.
* Fill in the ADR's Cost Impact section with only the components in its Changes table.

### Self Review
Before requesting user approval, go through every item. Fix each one that fails, then summarize the fixes for the user.

- [ ] **Scope:** Does the ADR answer every requirement in the issue, and nothing beyond it?
- [ ] **Rules:** Does the design follow every file in `.claude/rules/`?
- [ ] **Deployable:** When the infra is already deployed, does the change deploy in one merge?
- [ ] **Consistency:** Do the diagrams, Components, Configuration, and Cost in `README.md` match the ADR's Changes table?
- [ ] **Verified:** Was every claim, rejected alternative, and price verified with AWS MCP?
- [ ] **Template:** Is every placeholder filled, with no invented resource names?

### Review
* Use `AskUserQuestion` to ask the user to review the ADR and `README.md`, including both cost sections, with two options:
  * **Approve:** the design is final.
  * **Reject:** ask the user what needs to change.
* Treat a free-text answer as the user's changes or questions.
* For each change, update the ADR and `README.md`, following every file in `.claude/rules/`, then run the Self Review again.
* Repeat until the user approves the design.

**Approval Gate: Wait for explicit user approval before committing.**

### Commit and push
* Check out `feature/task-$task_number` from an up-to-date `main`, following the git rules.
* Stage only the files under `docs/architecture/`.
* Commit and push the branch:
```bash
git push -u origin feature/task-$task_number
```
* Tell the user to run `implement-infra` next. Report nothing else.
