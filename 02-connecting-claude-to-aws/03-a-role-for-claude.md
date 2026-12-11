# A Role for Claude

Give Claude its own role with only the permissions this project needs, instead of your login's permissions.

## Before You Start

* You are logged in with `aws login` as your IAM user.

## 1. Create the Role

In the IAM console, choose Roles, then Create role:

1. Trusted entity: AWS account, This account.
2. Policies: skip this step. The role starts with no permissions.
3. Name: `claude-code`.

## 2. Add a Profile

Add this to `~/.aws/config`. Replace `<account-id>` with your account ID.

```
[profile claude-code]
role_arn = arn:aws:iam::<account-id>:role/claude-code
source_profile = default
region = us-east-1
```

Check it:

```
aws s3 ls --profile claude-code
```

You should see `AccessDenied` with `assumed-role/claude-code` in the message. The role has no permissions yet.

## 3. Point Claude to the Profile

In your project folder, create `.claude/settings.json`:

```json
{
  "env": {
    "AWS_PROFILE": "claude-code"
  }
}
```

Start Claude Code in that folder and ask:

```
Which AWS identity are you using?
```

It should show the `assumed-role/claude-code` ARN.
