# Session Context

## 1. Log In

If your session has expired, log in again:

```
aws login
```

## 2. Create Buckets with a Tag

Start Claude Code in your project folder, and give Claude this prompt:

```
Tag to apply for AWS resources: cost-center 101. Create an S3 bucket.
```

Ask Claude to create one more bucket:

```
Create one more S3 bucket.
```

You should see the tag on both buckets.

Ask Claude to delete the buckets:

```
Delete the S3 buckets you created.
```

## 3. Create a Bucket in a New Session

Clear the conversation:

```
/clear
```

Ask Claude to create a new bucket:

```
Create an S3 bucket.
```

You should see no tag on this bucket.

## 4. Clean Up

Ask Claude to delete the bucket:

```
Delete the S3 buckets you created.
```
