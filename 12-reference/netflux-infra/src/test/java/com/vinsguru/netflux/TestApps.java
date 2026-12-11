package com.vinsguru.netflux;

import com.vinsguru.netflux.config.AppConfig;
import com.vinsguru.netflux.config.SharedConfig;
import software.amazon.awscdk.App;
import software.amazon.awscdk.AppProps;
import software.amazon.awscdk.Stack;
import software.amazon.awscdk.assertions.Template;
import tools.jackson.databind.json.JsonMapper;

import java.io.File;
import java.util.List;
import java.util.Map;

/**
 * Builds the app from the real environment config, with Lambda bundling skipped.
 */
final class TestApps {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private TestApps() {
    }

    static AppConfig devConfig() {
        return MAPPER.readValue(new File("environments/dev/config.json"), AppConfig.class);
    }

    static SharedConfig sharedConfig() {
        return MAPPER.readValue(new File("environments/shared/config.json"), SharedConfig.class);
    }

    static App devApp() {
        var app = newApp();
        InfraApp.buildEnvironment(app, devConfig());
        return app;
    }

    static App sharedApp() {
        var app = newApp();
        InfraApp.buildShared(app, sharedConfig());
        return app;
    }

    static Stack stack(final App app, final String stackId) {
        return (Stack) app.getNode().findChild(stackId);
    }

    static Template template(final App app, final String stackId) {
        return Template.fromStack(stack(app, stackId));
    }

    private static App newApp() {
        return new App(AppProps.builder()
                .context(Map.of(
                        "aws:cdk:bundling-stacks", List.of(),
                        "@aws-cdk/core:defaultCrossStackReferences", "strong"))
                .build());
    }
}
