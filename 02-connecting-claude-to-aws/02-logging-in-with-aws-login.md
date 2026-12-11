# Logging in with aws login

## 1. Log In

```
aws login
```

Your browser opens. Sign in as your IAM user. The session lasts up to 12 hours.

**This is what AWS recommends. Long-term access keys are no longer recommended.**

## 2. Set a Default Region

Pick the region closest to you. For example:

```
aws configure set region us-east-1
```

## 3. Check

```
aws sts get-caller-identity
```

You should see your account ID and your IAM user's ARN.

To end the session:

```
aws logout
```

## Links

* [Sign in with aws login](https://docs.aws.amazon.com/signin/latest/userguide/command-line-sign-in.html)