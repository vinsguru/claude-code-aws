# Setting Up the Infra Repository

## 1. Create the Repository

* On GitHub, create an empty repository named `netflux-infra`.

## 2. Set the App Repository URL

* Open `.claude/CLAUDE.md` in the [netflux-infra](netflux-infra) code.
* Replace `<netflux-app-url>` with the URL of your `netflux-app` repository.

## 3. Push the Code

* Push the `netflux-infra` code, using the URL of your new repository

```
cd netflux-infra
git init
git add .
git commit -m "Initial commit"
git branch -M main
git remote add origin <netflux-infra-url>
git push -u origin main
```

You should see the `.claude` folder on GitHub.
