package com.vinsguru.netflux.stacks;

import com.vinsguru.netflux.config.AppConfig;
import com.vinsguru.netflux.config.ParameterConfig;
import software.amazon.awscdk.Acknowledgment;
import software.amazon.awscdk.Stack;
import software.amazon.awscdk.StackProps;
import software.amazon.awscdk.Validations;
import software.amazon.awscdk.services.ec2.IVpc;
import software.amazon.awscdk.services.ecs.Cluster;
import software.amazon.awscdk.services.ecs.ContainerInsights;
import software.amazon.awscdk.services.servicediscovery.IPrivateDnsNamespace;
import software.amazon.awscdk.services.servicediscovery.PrivateDnsNamespace;
import software.constructs.Construct;

/**
 * The ECS cluster and the Cloud Map private DNS namespace shared by every backend service,
 * with the SSM parameters the service stacks read them from.
 */
public class ComputeStack extends Stack {

    private final IPrivateDnsNamespace namespace;

    public ComputeStack(final Construct scope,
                        final String id,
                        final StackProps props,
                        final AppConfig config,
                        final IVpc vpc) {
        super(scope, id, props);

        var compute = config.compute();

        var cluster = Cluster.Builder.create(this, compute.clusterConstructId())
                .clusterName(compute.clusterName())
                .vpc(vpc)
                .containerInsightsV2(ContainerInsights.DISABLED)
                .build();
        Validations.of(cluster).acknowledge(Acknowledgment.builder()
                .id("AwsSolutions-ECS4")
                .reason("Observability standards forbid Container Insights; CPU and memory come from the free AWS/ECS metrics.")
                .build());

        this.namespace = PrivateDnsNamespace.Builder.create(this, compute.namespaceConstructId())
                .name(compute.namespaceName())
                .vpc(vpc)
                .build();

        StackSupport.publish(this, compute.clusterNameParameter(), cluster.getClusterName());
        StackSupport.publish(this, compute.clusterArnParameter(), cluster.getClusterArn());
        StackSupport.publish(this, compute.namespaceIdParameter(), namespace.getNamespaceId());
        StackSupport.publish(this, compute.namespaceArnParameter(), namespace.getNamespaceArn());
        StackSupport.publish(this, compute.namespaceNameParameter(), namespace.getNamespaceName());
        compute.serviceUrlParameters()
                .forEach(url -> StackSupport.publish(this, new ParameterConfig(url.constructId(), url.name()), url.value()));
    }

    public IPrivateDnsNamespace getNamespace() {
        return namespace;
    }
}
