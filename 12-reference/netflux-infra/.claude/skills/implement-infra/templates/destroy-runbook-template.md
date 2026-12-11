# Destroy Runbook

Clear every blocker first, then destroy the environment's stacks. Destroy the shared stacks only after the last environment is gone.

### Step [[N]]: [[Clear a blocker, e.g. empty the site bucket]]

Command:
```bash
[[Command that clears the blocker]]
```

Notes: [[Optional. How to find the resource's name, if it isn't known.]]

<!-- Repeat the step block per blocker. -->

### Step [[N+1]]: Destroy the environment's stacks

Command:
```bash
cdk destroy --all -c env={env}
```

### Step [[N+2]]: Destroy the shared stacks (last environment only)

Command:
```bash
[[Command that clears each shared blocker, e.g. delete the images in each image repository]]
cdk destroy --all -c env=shared
```
