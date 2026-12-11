package com.vinsguru.netflux.stacks;

import com.vinsguru.netflux.config.AppConfig;
import com.vinsguru.netflux.config.ServiceConfig;
import software.amazon.awscdk.Stack;
import software.amazon.awscdk.StackProps;
import software.amazon.awscdk.services.apigatewayv2.IHttpApi;
import software.amazon.awscdk.services.cloudwatch.Dashboard;
import software.amazon.awscdk.services.cloudwatch.IMetric;
import software.amazon.awscdk.services.cloudwatch.MetricOptions;
import software.amazon.awscdk.services.cloudwatch.Stats;
import software.constructs.Construct;

import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * The environment's overview dashboard: one graph per golden metric with one line per backend
 * service, CPU and memory from AWS/ECS, an API Gateway row, and links to every service dashboard.
 */
public class ObservabilityStack extends Stack {

    public ObservabilityStack(final Construct scope,
                              final String id,
                              final StackProps props,
                              final AppConfig config,
                              final IHttpApi httpApi) {
        super(scope, id, props);

        var observability = config.observability();
        var services = config.services();

        var dashboard = Dashboard.Builder.create(this, observability.overviewDashboardConstructId())
                .dashboardName(observability.overviewDashboardName())
                .build();

        dashboard.addWidgets(Dashboards.links(links(config)));

        dashboard.addWidgets(
                Dashboards.graph("Requests", Dashboards.COUNT, perService(services, service ->
                        Dashboards.serviceMetric(config, service, Dashboards.LATENCY, Stats.SAMPLE_COUNT, service.name()))),
                Dashboards.graph("p99 latency", Dashboards.MILLISECONDS, perService(services, service ->
                        Dashboards.serviceMetric(config, service, Dashboards.LATENCY, Dashboards.P99, service.name()))),
                Dashboards.graph("Fault rate (5xx)", Dashboards.PERCENT, rates(config, Dashboards.FAULT)),
                Dashboards.graph("Error rate (4xx)", Dashboards.PERCENT, rates(config, Dashboards.ERROR)));

        dashboard.addWidgets(
                Dashboards.graph("CPU", Dashboards.PERCENT, perService(services, service ->
                        Dashboards.ecsMetric(config, service, Dashboards.CPU_UTILIZATION, service.name()))),
                Dashboards.graph("Memory", Dashboards.PERCENT, perService(services, service ->
                        Dashboards.ecsMetric(config, service, Dashboards.MEMORY_UTILIZATION, service.name()))));

        dashboard.addWidgets(
                Dashboards.graph("API requests", Dashboards.COUNT, List.of(
                        httpApi.metricCount(apiOptions(config, Stats.SUM, "Requests")))),
                Dashboards.graph("API 4xx", Dashboards.COUNT, List.of(
                        httpApi.metricClientError(apiOptions(config, Stats.SUM, "4xx")))),
                Dashboards.graph("API 5xx", Dashboards.COUNT, List.of(
                        httpApi.metricServerError(apiOptions(config, Stats.SUM, "5xx")))),
                Dashboards.graph("API p99 latency", Dashboards.MILLISECONDS, List.of(
                        httpApi.metricLatency(apiOptions(config, Dashboards.P99, "Latency")),
                        httpApi.metricIntegrationLatency(apiOptions(config, Dashboards.P99, "Integration latency")))));
    }

    private static List<IMetric> perService(final List<ServiceConfig> services,
                                            final Function<ServiceConfig, IMetric> metric) {
        return services.stream()
                .map(metric)
                .toList();
    }

    private static List<IMetric> rates(final AppConfig config, final String metricName) {
        var services = config.services();
        // Each line's expression needs its own metric ID within the graph.
        return IntStream.range(0, services.size())
                .<IMetric>mapToObj(index -> rate(config, services.get(index), metricName, String.format("m%d", index)))
                .toList();
    }

    private static IMetric rate(final AppConfig config,
                                final ServiceConfig service,
                                final String metricName,
                                final String id) {
        var average = Dashboards.serviceMetric(config, service, metricName, Stats.AVERAGE, service.name());
        return Dashboards.percent(id, average, service.name(), Dashboards.period(config));
    }

    private static MetricOptions apiOptions(final AppConfig config, final String statistic, final String label) {
        return MetricOptions.builder()
                .statistic(statistic)
                .period(Dashboards.period(config))
                .label(label)
                .build();
    }

    private static String links(final AppConfig config) {
        var serviceLinks = config.services()
                .stream()
                .map(service -> String.format("[%s](%s)", service.name(), Dashboards.dashboardUrl(config, service.dashboardName())))
                .collect(Collectors.joining(" · "));
        return String.format("**Service dashboards:** %s · [Application Signals](%s)",
                serviceLinks, Dashboards.applicationSignalsUrl(config));
    }
}
