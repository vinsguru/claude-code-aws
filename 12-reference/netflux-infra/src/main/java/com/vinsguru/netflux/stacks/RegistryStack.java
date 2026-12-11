package com.vinsguru.netflux.stacks;

import com.vinsguru.netflux.config.RegistryConfig;
import com.vinsguru.netflux.config.RepositoryConfig;
import software.amazon.awscdk.Acknowledgment;
import software.amazon.awscdk.RemovalPolicy;
import software.amazon.awscdk.Stack;
import software.amazon.awscdk.StackProps;
import software.amazon.awscdk.Validations;
import software.amazon.awscdk.services.ecr.Repository;
import software.amazon.awscdk.services.ecr.TagMutability;
import software.amazon.awscdk.services.iam.AccountPrincipal;
import software.amazon.awscdk.services.iam.Effect;
import software.amazon.awscdk.services.iam.IPrincipal;
import software.amazon.awscdk.services.iam.PolicyStatement;
import software.constructs.Construct;

import java.util.List;

/**
 * Shared ECR repositories, one per backend service, pullable by every environment's account.
 */
public class RegistryStack extends Stack {

    private static final List<String> PULL_ACTIONS = List.of(
            "ecr:BatchGetImage",
            "ecr:GetDownloadUrlForLayer",
            "ecr:DescribeImages");

    public RegistryStack(final Construct scope,
                         final String id,
                         final StackProps props,
                         final RegistryConfig config) {
        super(scope, id, props);

        var pullPrincipals = config.pullAccounts()
                .stream()
                .<IPrincipal>map(AccountPrincipal::new)
                .toList();

        config.repositories()
                .forEach(repository -> createRepository(repository, pullPrincipals));
    }

    private void createRepository(final RepositoryConfig config, final List<IPrincipal> pullPrincipals) {
        var repository = Repository.Builder.create(this, config.constructId())
                .repositoryName(config.repositoryName())
                .imageTagMutability(TagMutability.IMMUTABLE)
                .imageScanOnPush(true)
                .emptyOnDelete(false)
                .removalPolicy(RemovalPolicy.DESTROY)
                .build();

        repository.addToResourcePolicy(PolicyStatement.Builder.create()
                .effect(Effect.ALLOW)
                .principals(pullPrincipals)
                .actions(PULL_ACTIONS)
                .build());

        Validations.of(repository).acknowledge(Acknowledgment.builder()
                .id("AwsSolutions-ECR1")
                .reason("Not open access: the policy allows only the configured environment accounts to pull and describe images.")
                .build());
    }
}
