# Pull Request: Checks

Applies to: every pull request a skill opens or pushes to.

* Skip this when the PR has no checks.
* Wait for every check on the PR to finish (`gh pr checks <pr-number> --watch`).
* When a check fails, read its log (`gh run view <run-id> --log-failed`).
  * Error in this PR's changes: fix it, push, and check again.
  * Any other error: stop and show it to the user.
