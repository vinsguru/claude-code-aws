# AWS MCP in Action

## 1. Log In

If your session has expired, log in again:

```
aws login
```

## 2. Check the AWS Identity

Start Claude Code in your project folder, and ask Claude which identity AWS MCP uses:

```
Using AWS MCP, check which AWS identity you are using.
```

You should see the `claude-code` role in the result (e.g., `assumed-role/claude-code/...`).

## 3. Check Regional Availability

Ask Claude whether Amazon Bedrock is available in Australia:

```
Is Amazon Bedrock available in Australia?
```

You should see the AWS Regions in Australia, and whether Amazon Bedrock is available in each one.

## 4. Check EC2 Pricing

Ask Claude about the price of a `t3.micro` instance in Australia:

```
How much does a t3.micro EC2 instance cost in Sydney?
```

You should see the price of a `t3.micro` instance in the AWS Regions in Australia.

If Claude can't get the price from AWS, attach the `AWSPriceListServiceFullAccess` policy to the `claude-code` role, and ask again.
