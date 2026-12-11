# Running Netflux Locally

## 1. Copy the App

Copy the `netflux-app` folder to your workspace.

## 2. Start Netflux

Docker builds and runs all the services, so you don't need Java on your machine.

Start the app from the `infrastructure` folder:

```
cd netflux-app/infrastructure
docker compose up
```

You should see:

* The three build containers finish (slower on the first run)
* The services start

## 3. Open Netflux

Open `http://localhost` in your browser.

You should see the Netflux home page.

## 4. Stop Netflux

Stop the app and remove the containers:

```
docker compose down
```
