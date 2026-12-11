# Auto Memory

## 1. Log In

If your session has expired, log in again:

```
aws login
```

## 2. Save the Tags to Memory

Start Claude Code in your project folder, and give Claude this prompt:

```
Always apply these tags when we create any AWS resource. cost-center: 101, team: platform
```

Check what Claude saved to memory:

```
/memory
```

You should see a note with both tags.

## 3. Create a Bucket in a New Session

Clear the conversation:

```
/clear
```

Ask Claude to create a new bucket:

```
Create an S3 bucket.
```

You should see both tags on the bucket, even though the prompt did not mention them.

## 4. Clean Up

Ask Claude to delete the bucket:

```
Delete the S3 buckets you created.
```
