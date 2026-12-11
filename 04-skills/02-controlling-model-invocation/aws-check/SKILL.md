---
name: aws-check
description: Check whether the AWS setup is ready (CLI version, login, role)
disable-model-invocation: true
---

Check whether my AWS setup is ready, and report the results using the below format.

1. Run `aws --version` to get the AWS CLI version.
2. Run `aws sts get-caller-identity` to check the login and the role.

```
🔍 AWS Check
AWS CLI : {version} {✅ if 2.32.0 or later, else ❌}
Login   : {Valid ✅ or Expired ❌}
Role    : {role name} {✅ if claude-code, else ❌}
```

If any check fails, add one short line on how to fix the problem.
