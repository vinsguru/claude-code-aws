# Setting Up AWS Access

## 1. Create an IAM User

Create an IAM user with admin access and console access. Use it instead of the root user.

This user is for you, not for Claude.

## 2. Install the AWS CLI

Follow the AWS guide for your operating system:
[Installing the AWS CLI](https://docs.aws.amazon.com/cli/latest/userguide/getting-started-install.html)

Check the version. It must be 2.32.0 or later.

```
aws --version
```
