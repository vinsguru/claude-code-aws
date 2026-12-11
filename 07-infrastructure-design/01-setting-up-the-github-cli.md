# Setting Up the GitHub CLI

## 1. Create a Personal Access Token

The token lets the GitHub CLI work with your repositories.

* Open https://github.com/settings/personal-access-tokens.
* Click **Generate new token**.
* Fill in the token details:
  * **Token name:** `claude-netflux`
  * **Repository access:** **All repositories**
* Add these permissions, each with **Read and write**:
  * Actions
  * Contents
  * Environments
  * Issues
  * Pull requests
  * Secrets
  * Variables
  * Workflows
* Click **Generate token**.
* Copy the token. GitHub shows the token only once.

## 2. Install the GitHub CLI

* Install the GitHub CLI from https://cli.github.com.
* Check the installation

```
gh --version
```

You should see the installed version.

## 3. Log In

* Log in with the token

```
gh auth login
```

* Choose these options:
  * **GitHub.com**
  * **HTTPS**
  * **Yes** to authenticate Git
  * **Paste an authentication token**
* Paste the token.

## 4. Check the Login

* Check the login

```
gh auth status
```

You should see your GitHub account, logged in.

## 5. Limit the Token (Optional)

After you create `netflux-app` and `netflux-infra` in the next lectures, you can limit the token to them:

* Open https://github.com/settings/personal-access-tokens.
* Select your token, and click **Edit**.
* Under **Repository access**:
  * Choose **Only select repositories**.
  * Select `netflux-app` and `netflux-infra`.
* Click **Save**.
