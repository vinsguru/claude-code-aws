# Setting Up the Pipeline

## Before You Start

* You are logged in with `aws login` as your IAM user.
* The infra code PR is merged into `main` in `netflux-infra`.

## 1. Give Claude Read Access

From here on, Claude has to check AWS to debug failures. It needs read access, but it still can't change anything.

* In the IAM console, open **Roles > claude-code**.
* Choose **Add permissions > Attach policies**.
* Select `ReadOnlyAccess`, then choose **Add permissions**.

Start Claude Code in `netflux-infra` and ask:

```
List the CloudFormation stacks in my account.
```

You should see a list of stacks, or an empty list. You should not see `AccessDenied`.

## 2. Create the GitHub Environments

Claude's GitHub token has no admin access, so you create the `dev` environment yourself, in both repos.

* Open `netflux-infra` on GitHub.
* Choose **Settings > Environments > New environment**.
* Name it `dev`, then choose **Configure environment**.
* Do the same in `netflux-app`.

## 3. Run the Skill

In Claude Code, in `netflux-infra`, run:

```
/setup-pipeline
```

* Answer Claude's questions.
* Review `pipeline/trust.yml` and `pipeline/trust-<account-id>.sh` before you approve.

## 4. Run the Trust Script

Claude's role can't create IAM resources, so you run the script with your own credentials. When Claude asks, run it from Claude Code with the `!` prefix:

```
! AWS_PROFILE=default ./pipeline/trust-<account-id>.sh
```

* Replace `<account-id>` with your account ID.
* If your `aws login` profile has another name, use that name instead of `default`.

You should see both stacks finish without errors. In the CloudFormation console, you should see:

* `CDKToolkit`
* `NetfluxPipelineTrust`

If the script fails, Claude reads the error and tells you how to fix it.

## 5. Check the PRs

Claude opens one PR in each repo.

* Open both PR links.
* Don't merge them yet.
