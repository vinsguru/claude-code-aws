---
name: tool-check
description: Check whether a tool is installed, and show the install command if not
arguments: [tool]
argument-hint: "[tool-name]"
---

Find the installed version of $tool, and report the result using the below format.

If $tool is installed:

```
🛠️ $tool version: {version}
```

If $tool is not installed:

```
❌ $tool is not installed
Install: {installation command (e.g., `brew install terraform`)}
```
