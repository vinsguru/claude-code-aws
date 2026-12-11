# Taking a Break

Destroy the dev stacks to stop the cost. Bring Netflux back when you return.

## 1. Destroy the Dev Stacks

* Go to the `netflux-infra` folder.
* If your default region is not the one in `environments/dev/config.json`, set it:

```
export AWS_REGION=us-west-2
```

* Empty the site bucket:

```
aws s3 rm "s3://$(aws cloudformation describe-stacks --stack-name EdgeDev --query "Stacks[0].Outputs[?OutputKey=='SiteBucketName'].OutputValue" --output text)" --recursive
```

* Empty the JWKS bucket:

```
aws s3 rm "s3://$(aws cloudformation list-stack-resources --stack-name AuthDev --query "StackResourceSummaries[?ResourceType=='AWS::S3::Bucket'].PhysicalResourceId" --output text)" --recursive
```

* Destroy the dev stacks. Answer `y` when asked:

```
cdk destroy --all -c env=dev
```

It can take up to 40 minutes.

* Delete the log groups left behind:

```
for LOG_GROUP in $(aws logs describe-log-groups --log-group-name-prefix NetfluxDev --query 'logGroups[].logGroupName' --output text); do
  aws logs delete-log-group --log-group-name "$LOG_GROUP"
done
```

## 2. Bring Netflux Back

* In the `netflux-infra` repo on GitHub, go to **Actions** > **Infra Deploy** > **Run workflow**.
* When it is green, go to the `netflux-app` repo > **Actions**.
* For each of the 4 release workflows, open its last run and click **Re-run all jobs**.

You should see Netflux running again when all 4 are green.
