# CLAUDE.md in Action

## 1. Log In

If your session has expired, log in again:

```
aws login
```

## 2. Remove the Tags from Auto Memory

Start Claude Code in your project folder, and open the memory files:

```
/memory
```

Open the auto memory folder, and delete the note with the tags. Then clear the conversation:

```
/clear
```

## 3. Add the Standards to CLAUDE.md

Create `.claude/CLAUDE.md` in your project folder with this content:

```markdown
# Hotel Booking

## AWS
* Region: us-west-2
* Use the AWS CLI for all AWS tasks

## Tagging Standards
Tag every AWS resource:
* cost-center: 101
* team: platform

## Naming Conventions
* S3 bucket names start with `hotel-booking-`
```

## 4. Create a Bucket in a New Session

Restart Claude Code, and ask Claude to create a bucket:

```
Create an S3 bucket.
```

You should see both tags on the bucket, and a name that starts with `hotel-booking-`.

## 5. Clean Up

Ask Claude to delete the bucket:

```
Delete the S3 buckets you created.
```
