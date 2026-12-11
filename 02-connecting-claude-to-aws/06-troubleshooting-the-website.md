# Troubleshooting the Website

## 1. Log In

Log in again to be safe:

```
aws login
```

## 2. Break the Site

Do this in the AWS console. Claude should not see what you changed.

1. Open S3, then your bucket, then Permissions.
2. Under Bucket policy, choose Edit.
3. Find the line with `AWS:SourceArn`. It ends with your distribution ID, like `distribution/E1ABC2DEF3GHIJ`.
4. Change the last character of the ID. For example, `J` becomes `K`.
5. Save.

## 3. Clear the CloudFront Cache

Without this, CloudFront keeps serving the cached page.

1. Open CloudFront, then your distribution, then Invalidations.
2. Choose Create invalidation.
3. Enter `/*` and create it.

Wait a minute, then open the site. It returns 403.

## 4. Ask Claude

Run `/clear` first, so Claude starts fresh with no memory of building the site.

Replace `<cloudfront-url>` with your site's URL.

```
My website <cloudfront-url> returns 403. It runs in my AWS account. Use the AWS CLI to find out why.
```
