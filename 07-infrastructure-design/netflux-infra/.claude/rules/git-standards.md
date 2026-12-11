---
description: Git commit, branch, and PR standards
---

# Git Standards

## Commit Messages

* Follow Conventional Commits: `<type>: <short description>`.
* Use one of these types: `feat`, `fix`, `chore`, `refactor`, `test`, `docs`.
* Write the description in lowercase, imperative tense, with no period at the end.
* End every commit Claude makes with a `Co-Authored-By` trailer.

```text
docs: add cache layer decision

Co-Authored-By: Claude <noreply@anthropic.com>
```

## Branches

* Use one branch per task, `feature/task-{id}`, created from `main`.
* Check out the branch when it already exists. Never recreate it.
* Never branch from another task branch.
* Never commit to `main` directly.

## Pull Requests

* Title every PR in Conventional Commits format.
