#!/usr/bin/env bash
# Sets up GitHub Actions trust for AWS account 111122223333.
# Run with admin credentials for this account. Safe to rerun.
set -euo pipefail

ACCOUNT="111122223333"
TRUST_REGION="us-west-2"
BOOTSTRAP_REGIONS=("us-west-2")
STACK_NAME="NetfluxPipelineTrust"
INFRA_ROLE_NAME="NetfluxInfraDeploy"
INFRA_SUBJECTS="repo:<owner>@<owner-id>/netflux-infra@<infra-repo-id>:pull_request,repo:<owner>@<owner-id>/netflux-infra@<infra-repo-id>:environment:dev"
CDK_CLI_VERSION="2.1140.0"

CURRENT_ACCOUNT=$(aws sts get-caller-identity --query Account --output text)
if [ "$CURRENT_ACCOUNT" != "$ACCOUNT" ]; then
  echo "Current credentials are for account $CURRENT_ACCOUNT, expected $ACCOUNT." >&2
  exit 1
fi

for REGION in "${BOOTSTRAP_REGIONS[@]}"; do
  (cd "$(mktemp -d)" && npx --yes "aws-cdk@$CDK_CLI_VERSION" bootstrap "aws://$ACCOUNT/$REGION")
done

# Keep the provider when this stack owns it. Skip it when another stack owns it.
PROVIDER_ARN="arn:aws:iam::$ACCOUNT:oidc-provider/token.actions.githubusercontent.com"
if aws cloudformation describe-stack-resource --stack-name "$STACK_NAME" --logical-resource-id GitHubOidcProvider --region "$TRUST_REGION" > /dev/null 2>&1; then
  CREATE_PROVIDER=true
elif aws iam get-open-id-connect-provider --open-id-connect-provider-arn "$PROVIDER_ARN" > /dev/null 2>&1; then
  CREATE_PROVIDER=false
else
  CREATE_PROVIDER=true
fi

aws cloudformation deploy \
  --template-file "$(dirname "$0")/trust.yml" \
  --stack-name "$STACK_NAME" \
  --region "$TRUST_REGION" \
  --capabilities CAPABILITY_NAMED_IAM \
  --no-fail-on-empty-changeset \
  --parameter-overrides \
    "CreateOidcProvider=$CREATE_PROVIDER" \
    "InfraRoleName=$INFRA_ROLE_NAME" \
    "InfraSubjects=$INFRA_SUBJECTS"
