# Rules in Action

## 1. Log In

If your session has expired, log in again:

```
aws login
```

## 2. Move the Standards to Rule Files

Copy the two files from the [rules](rules/) folder into `.claude/rules/` in your project folder:

* `tagging-standards.md`
* `naming-conventions.md`

Replace the content of `.claude/CLAUDE.md` with this:

```markdown
# Hotel Booking

A web app for booking hotel rooms.

## AWS
* Region: us-west-2
* Use the AWS CLI for all AWS tasks
```

## 3. Create a Bucket in a New Session

Restart Claude Code, and ask Claude to create a bucket:

```
Create an S3 bucket.
```

You should see both tags on the bucket, and a name that starts with `hotel-booking-`.

## 4. Clean Up

Ask Claude to delete the bucket:

```
Delete the S3 buckets you created.
```
