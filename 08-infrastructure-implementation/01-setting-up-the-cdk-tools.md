# Setting Up the CDK Tools

Claude builds the CDK code, runs the tests, and runs `cdk synth` on your machine. These tools must be installed first.

## Option 1: Ask Claude to Install the Tools

Ask Claude:

```
Check if these tools are installed on my machine:

* Java 25 or above
* Maven
* Node.js 24
* AWS CDK CLI
* Docker

Install whatever is missing.
Then show me the version of each tool.
```

* Review each install command before you approve it.
* If a command needs your admin password, run that command yourself.

You should see the version of each tool.

## Option 2: Install the Tools Manually

### 1. Install Java 25

* Install the [Eclipse Temurin 25](https://adoptium.net/temurin/releases/?version=25) JDK.
* Check the version:

```
java -version
```

You should see version `25`.

### 2. Install Maven

* Install [Maven](https://maven.apache.org/install.html).
* Check the version:

```
mvn -version
```

You should see the Maven version, using Java `25`.

### 3. Install Node.js

* The CDK CLI runs on Node.js.
* Install [Node.js 24](https://nodejs.org/en/download). AWS CDK doesn't support newer versions yet.
* Check the version:

```
node --version
```

You should see version `v24`.

### 4. Install the AWS CDK CLI

* Install the CLI with npm:

```
npm install -g aws-cdk
```

* Check the version:

```
cdk --version
```

You should see the CDK CLI version.

### 5. Install Docker

* CDK uses Docker to build the Lambda code.
* Install [Docker](https://docs.docker.com/get-started/get-docker/).
* Check the version:

```
docker --version
```

You should see the Docker version.
