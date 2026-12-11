# Task 1: Initial Architecture

## Title

Copy this title into the GitHub issue:

```text
Initial Architecture for Netflux on AWS
```

## Description

Copy this description into the GitHub issue:

````markdown
Design and build the AWS infrastructure to run Netflux: three backend services and a static frontend.

## Overview

* **Domain:** To be decided. Use the CloudFront domain for now.
* **Persistence:** PostgreSQL.

## Frontend

* Static HTML, CSS, and JavaScript. No server-side rendering.
* Single-page app with hash-based routing (`#/...`), so every page loads from `index.html`.
* Calls the backend APIs under `/api/*`.

## Backend Services

All services are Docker images listening on port `8080`.

| Service | Route | Dependencies |
| :--- | :--- | :--- |
| movie-service | `/api/movies/*` | PostgreSQL (`movie_db`) |
| user-service | `/api/users/*` | PostgreSQL (`user_db`) |
| recommendation-service | `/api/recommendations/*` | Calls movie-service and user-service |

## Security

* user-service handles sign-up and login, and issues JWTs.
* Generate a key pair for JWT.
  * Inject the private key into user-service at startup.
  * Make the public key available for token validation.
* No service validates JWTs itself. Validate them upfront with a managed AWS feature.
* Extract the user ID from a valid token and pass it to the services in the `X-User-Id` header. Every service trusts this header.
* Public endpoints:
  * `POST /api/users/login`
  * `POST /api/users/register`
* Every other endpoint requires a valid JWT.

## Secrets and Configuration

* Store database credentials and the JWT private key in Secrets Manager.

**movie-service**

```text
SPRING_DATASOURCE_URL=jdbc:postgresql://<host>:5432/movie_db
SPRING_DATASOURCE_USERNAME=<username>
SPRING_DATASOURCE_PASSWORD=<password>
```

**user-service**

```text
SPRING_DATASOURCE_URL=jdbc:postgresql://<host>:5432/user_db
SPRING_DATASOURCE_USERNAME=<username>
SPRING_DATASOURCE_PASSWORD=<password>
RSA_PRIVATE-KEY=<private key file content>
RSA_KEY-ID=<key id>
APP_JWT_ISSUER=<issuer-url>
APP_JWT_AUDIENCE=netflux
```

**recommendation-service**

```text
APP_USER-SERVICE_BASE-URL=http://<user-service>:8080
APP_MOVIE-SERVICE_BASE-URL=http://<movie-service>:8080
```

## Observability

* Enable logs only.
* Traces and metrics are out of scope for now.
````
