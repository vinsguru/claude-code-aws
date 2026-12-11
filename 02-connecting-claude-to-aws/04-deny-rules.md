# Deny Rules

Claude can override the role with `--profile default` and use your admin access. A deny rule blocks any aws command with `--profile`, so Claude stays on the `claude-code` role.

Update `.claude/settings.json` in your project folder:

```json
{
  "env": {
    "AWS_PROFILE": "claude-code"
  },
  "permissions": {
    "deny": [
      "Bash(aws *--profile*)"
    ]
  }
}
```

## More Deny Rules

You can add more deny rules in the same way. For example:

```json
"deny": [
  "Bash(aws *--profile*)",
  "Bash(rm -rf *)",
  "Bash(aws s3 rb *)",
  "Bash(git push --force*)",
  "Read(./.env)"
]
```

* `rm -rf *`: no recursive deletes on your machine.
* `aws s3 rb *`: no bucket deletes.
* `git push --force*`: no force pushes.
* `Read(./.env)`: Claude can't read your secrets file.