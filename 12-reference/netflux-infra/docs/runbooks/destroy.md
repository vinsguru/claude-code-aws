# Destroy Runbook

Clear every blocker first, then destroy the environment's stacks. Destroy the shared stacks only after the last environment is gone.

Set `ENV` to the environment and `ENV_TITLE` to its title-case form (e.g. `dev` and `Dev`), with credentials for its account and region from `environments/{env}/config.json`.

### Step 1: Empty the site bucket

Command:
```bash
SITE_BUCKET=$(aws cloudformation describe-stacks --stack-name "Edge${ENV_TITLE}" \
  --query "Stacks[0].Outputs[?OutputKey=='SiteBucketName'].OutputValue" --output text)
aws s3 rm "s3://${SITE_BUCKET}" --recursive
```

Notes: The bucket name is the `SiteBucketName` output of the edge stack (`edge.stackId` in config). The bucket is unversioned, so `s3 rm` removes every object.

### Step 2: Empty the JWKS bucket

Command:
```bash
JWKS_BUCKET=$(aws cloudformation list-stack-resources --stack-name "Auth${ENV_TITLE}" \
  --query "StackResourceSummaries[?ResourceType=='AWS::S3::Bucket'].PhysicalResourceId" --output text)
aws s3 rm "s3://${JWKS_BUCKET}" --recursive
```

Notes: The auth stack (`auth.stackId` in config) owns exactly one bucket, which holds `/.well-known/jwks.json` and `/.well-known/openid-configuration`.

### Step 3: Destroy the environment's stacks

Command:
```bash
cdk destroy --all -c env=${ENV}
```

Notes: Secrets Manager schedules the master, database, and signing key secrets for deletion. Their names end in the stack GUID, so a later redeploy doesn't collide with them.

### Step 4: Destroy the shared stacks (last environment only)

Command:
```bash
for REPOSITORY in netflux/movie-service netflux/user-service netflux/recommendation-service; do
  IMAGES=$(aws ecr list-images --repository-name "$REPOSITORY" --query 'imageIds[*]' --output json)
  if [ "$IMAGES" != "[]" ]; then
    aws ecr batch-delete-image --repository-name "$REPOSITORY" --image-ids "$IMAGES"
  fi
done
cdk destroy --all -c env=shared
```

Notes: The repository names are `registry.repositories[].repositoryName` in `environments/shared/config.json`. `batch-delete-image` takes at most 100 image IDs per call, so repeat the loop until every repository is empty.
