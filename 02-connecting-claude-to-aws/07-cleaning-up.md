# Cleaning Up

## 1. Log In

Log in again to be safe:

```
aws login
```

## 2. Ask Claude

Run `/clear` first, so Claude has to find the site's resources on its own.

Replace `<cloudfront-url>` with your site's URL.

```
Can you delete my static site running in my AWS account? <cloudfront-url>
```

Removing CloudFront can take up to 10 minutes or so. Be patient.
