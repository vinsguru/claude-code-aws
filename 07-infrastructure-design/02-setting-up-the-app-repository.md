# Setting Up the App Repository

## 1. Create the Repository

* On GitHub, create an empty repository named `netflux-app`.

## 2. Add the .gitignore

The .gitignore keeps build files and the local setup out of the repository.

* Create `.gitignore` in the root of your `netflux-app` folder, with this content

```
# Build output
**/target/

# IDE
.idea/
*.iml
.vscode/

# OS
.DS_Store

# Local setup
infrastructure/
```

## 3. Push the Code

* Push the [netflux-app](../sec07/netflux-app) code, using the URL of your new repository

```
cd netflux-app
git init
git add .
git commit -m "Initial commit"
git branch -M main
git remote add origin <netflux-app-url>
git push -u origin main
```

You should see the three services and the `frontend` folder on GitHub.
