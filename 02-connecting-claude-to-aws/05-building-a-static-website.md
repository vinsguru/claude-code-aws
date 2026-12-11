# Building a Static Website

## 1. Log In

If your session might have expired, log in again:

```
aws login
```

## 2. Give the Role Access

In the IAM console, open the `claude-code` role and attach these policies:

* `AmazonS3FullAccess`
* `CloudFrontFullAccess`

## 3. Ask Claude

```
Build a simple static website on AWS using the AWS CLI.
Create a private S3 bucket and upload one index.html page that says "Hello from Claude Code".
Serve it through CloudFront.
When it's done, give me the CloudFront URL.
```
