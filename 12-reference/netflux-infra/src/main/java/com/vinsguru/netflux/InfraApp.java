package com.vinsguru.netflux;

import com.vinsguru.netflux.config.AppConfig;
import com.vinsguru.netflux.config.SharedConfig;
import com.vinsguru.netflux.stacks.ApiStack;
import com.vinsguru.netflux.stacks.AuthStack;
import com.vinsguru.netflux.stacks.ComputeStack;
import com.vinsguru.netflux.stacks.DataStack;
import com.vinsguru.netflux.stacks.EdgeStack;
import com.vinsguru.netflux.stacks.NatStack;
import com.vinsguru.netflux.stacks.NetworkStack;
import com.vinsguru.netflux.stacks.ObservabilityStack;
import com.vinsguru.netflux.stacks.RegistryStack;
import com.vinsguru.netflux.stacks.ServiceStack;
import com.vinsguru.netflux.stacks.SharedObservabilityStack;
import io.github.cdklabs.cdknag.AwsSolutionsChecks;
import software.amazon.awscdk.App;
import software.amazon.awscdk.Environment;
import software.amazon.awscdk.StackProps;
import software.amazon.awscdk.Tags;
import software.amazon.awscdk.Validations;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.io.File;
import java.util.Objects;

public final class InfraApp {

    private static final String ENV_CONTEXT = "env";
    private static final String SHARED_ENV = "shared";
    private static final String CONFIG_PATH = "environments/%s/config.json";
    private static final String MANAGED_BY = "AWS-CDK-Java";

    private InfraApp() {
    }

    public static void main(final String[] args) {
        var app = new App();
        var env = (String) app.getNode().tryGetContext(ENV_CONTEXT);
        if (Objects.isNull(env)) {
            throw new IllegalArgumentException("Pass the environment with -c env=<name>, e.g. -c env=dev or -c env=shared");
        }

        if (SHARED_ENV.equals(env)) {
            buildShared(app, loadConfig(env, SharedConfig.class));
        } else {
            buildEnvironment(app, loadConfig(env, AppConfig.class));
        }

        Validations.of(app).addPlugins(new AwsSolutionsChecks(app));
        app.synth();
    }

    public static void buildShared(final App app, final SharedConfig config) {
        tag(app, config.environment());
        var props = stackProps(config.account(), config.region());
        new RegistryStack(app, config.registry().stackId(), props, config.registry());
        new SharedObservabilityStack(app, config.observability().stackId(), props, config.observability());
    }

    public static void buildEnvironment(final App app, final AppConfig config) {
        tag(app, config.environment());
        var props = stackProps(config.account(), config.region());

        var network = new NetworkStack(app, config.network().stackId(), props, config);

        var nat = new NatStack(app, config.nat().stackId(), props, config.nat(), network.getVpc(), network.getAppSubnets());

        var auth = new AuthStack(app, config.auth().stackId(), props, config);

        var data = new DataStack(app, config.database().stackId(), props, config,
                network.getVpc(), network.getAppSubnets(), network.getServiceSecurityGroups());
        data.addStackDependency(nat, "The database setup Lambda reaches Secrets Manager only through NAT");

        var compute = new ComputeStack(app, config.compute().stackId(), props, config, network.getVpc());

        var services = config.services()
                .stream()
                .map(service -> {
                    var stack = new ServiceStack(app, service.stackId(), props, config, service);
                    stack.addStackDependency(network);
                    stack.addStackDependency(nat);
                    stack.addStackDependency(compute);
                    stack.addStackDependency(data);
                    stack.addStackDependency(auth);
                    return stack;
                })
                .toList();

        var api = new ApiStack(app, config.api().stackId(), props, config, auth.getIssuer(),
                network.getVpc(), network.getAppSubnets(), network.getVpcLinkSecurityGroup(), compute.getNamespace());
        services.forEach(api::addStackDependency);

        new EdgeStack(app, config.edge().stackId(), props, config, api.getHttpApi());

        new ObservabilityStack(app, config.observability().stackId(), props, config, api.getHttpApi());
    }

    private static void tag(final App app, final String environment) {
        Tags.of(app).add("Environment", environment);
        Tags.of(app).add("ManagedBy", MANAGED_BY);
    }

    private static StackProps stackProps(final String account, final String region) {
        return StackProps.builder()
                .env(Environment.builder()
                        .account(account)
                        .region(region)
                        .build())
                .build();
    }

    private static <T> T loadConfig(final String env, final Class<T> type) {
        var mapper = JsonMapper.builder().build();
        var configFile = new File(String.format(CONFIG_PATH, env));
        try {
            return mapper.readValue(configFile, type);
        } catch (JacksonException e) {
            throw new RuntimeException(String.format("Failed to parse config file: %s", configFile.getPath()), e);
        }
    }
}
