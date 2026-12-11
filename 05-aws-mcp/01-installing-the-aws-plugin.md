# Installing the AWS Plugin

## 1. Log In

The AWS MCP server needs your AWS credentials. If your session has expired, log in again:

```
aws login
```

## 2. Install uv

uv is a Python package manager. The AWS plugin uses uv to run a small local proxy to connect to the AWS MCP server. Install uv for your system:

macOS:

```
brew install uv
```

Windows (PowerShell):

```
powershell -ExecutionPolicy ByPass -c "irm https://astral.sh/uv/install.ps1 | iex"
```

Check the installation:

```
uv --version
```

You should see the uv version.

## 3. Install the AWS Plugin

The AWS plugin sets up the connection to the AWS MCP server. It also comes with AWS skills, which are best-practice guides for Claude.

Start Claude Code in your project folder, and run:

```
/plugin install aws-core@claude-plugins-official
```

Review what the plugin adds, then choose **Install for all collaborators on this repository (project scope)**.

You should see `Plugin is now active.`

## 4. Connect to the AWS MCP Server

The `/mcp` command lists all the MCP servers available in Claude Code. Open the list:

```
/mcp
```

Select `plugin:aws-core:aws-mcp`, then enable and connect to the server.

You should see the AWS MCP server connected.

If you see `Failed to reconnect to plugin:aws-core:aws-mcp: -32602`, your AWS login has expired. Run `aws login` again, and reconnect from `/mcp`.

## 5. Explore the AWS Skills

The plugin also comes with AWS skills: best-practice guides that Claude loads automatically when a task needs them. To see the skills, type:

```
/aws-core:
```

You should see the plugin's skills (e.g., `/aws-core:aws-cdk`, `/aws-core:aws-iam`).
