package com.vinsguru.netflux.stacks;

import com.vinsguru.netflux.config.AppConfig;
import com.vinsguru.netflux.config.ServiceConfig;
import software.amazon.awscdk.Duration;
import software.amazon.awscdk.services.cloudwatch.GraphWidget;
import software.amazon.awscdk.services.cloudwatch.IMetric;
import software.amazon.awscdk.services.cloudwatch.MathExpression;
import software.amazon.awscdk.services.cloudwatch.Metric;
import software.amazon.awscdk.services.cloudwatch.Stats;
import software.amazon.awscdk.services.cloudwatch.TextWidget;
import software.amazon.awscdk.services.cloudwatch.YAxisProps;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Metric and widget builders shared by the overview dashboard and the per-service dashboards, so
 * every graph labels its lines and its axis the same way.
 */
final class Dashboards {

    static final String LATENCY = "Latency";
    static final String FAULT = "Fault";
    static final String ERROR = "Error";
    static final String CPU_UTILIZATION = "CPUUtilization";
    static final String MEMORY_UTILIZATION = "MemoryUtilization";
    static final String JVM_HEAP_USED = "JVMMemoryHeapUsed";
    static final String JVM_NON_HEAP_USED = "JVMMemoryNonHeapUsed";
    static final String JVM_GC_DURATION = "JVMGCDuration";
    static final String JVM_GC_COUNT = "JVMGCCount";
    static final String JVM_THREAD_COUNT = "JVMThreadCount";

    static final String OPERATION_DIMENSION = "Operation";
    static final String REMOTE_SERVICE_DIMENSION = "RemoteService";
    static final String REMOTE_OPERATION_DIMENSION = "RemoteOperation";

    static final String COUNT = "Count";
    static final String MILLISECONDS = "Milliseconds";
    static final String PERCENT = "Percent";
    static final String BYTES = "Bytes";

    static final String P99 = Stats.p(99);

    private static final String SERVICE_DIMENSION = "Service";
    private static final String ENVIRONMENT_DIMENSION = "Environment";
    private static final String CLUSTER_DIMENSION = "ClusterName";
    private static final String SERVICE_NAME_DIMENSION = "ServiceName";

    private static final String RATE_EXPRESSION = "100 * %s";
    private static final String SEARCH_EXPRESSION = "SEARCH('{%s,%s} MetricName=\"%s\" %s', '%s', %d)";
    private static final String SEARCH_TERM = "%s=\"%s\"";

    private static final String DASHBOARD_URL = "https://%s.console.aws.amazon.com/cloudwatch/home?region=%s#dashboards/dashboard/%s";
    private static final String APPLICATION_SIGNALS_URL = "https://%s.console.aws.amazon.com/cloudwatch/home?region=%s#application-signals:services";

    private static final int GRAPH_WIDTH = 6;
    private static final int GRAPH_HEIGHT = 6;
    private static final int TEXT_WIDTH = 24;
    private static final int TEXT_HEIGHT = 2;

    private Dashboards() {
    }

    static Duration period(final AppConfig config) {
        return Duration.seconds(config.observability().periodSeconds());
    }

    /**
     * One service-level Application Signals metric, labeled with the service name.
     */
    static Metric serviceMetric(final AppConfig config,
                                final ServiceConfig service,
                                final String metricName,
                                final String statistic,
                                final String label) {
        return Metric.Builder.create()
                .namespace(config.observability().applicationSignalsNamespace())
                .metricName(metricName)
                .dimensionsMap(Map.of(
                        SERVICE_DIMENSION, service.name(),
                        ENVIRONMENT_DIMENSION, config.environment()))
                .statistic(statistic)
                .period(period(config))
                .label(label)
                .build();
    }

    /**
     * A free AWS/ECS service metric (CPU or memory), labeled with the service name.
     */
    static Metric ecsMetric(final AppConfig config,
                            final ServiceConfig service,
                            final String metricName,
                            final String label) {
        return Metric.Builder.create()
                .namespace(config.observability().ecsNamespace())
                .metricName(metricName)
                .dimensionsMap(Map.of(
                        CLUSTER_DIMENSION, config.compute().clusterName(),
                        SERVICE_NAME_DIMENSION, service.serviceName()))
                .statistic(Stats.AVERAGE)
                .period(period(config))
                .label(label)
                .build();
    }

    /**
     * Fault and Error are 0 or 1 per request, so their average times 100 is a percentage.
     */
    static MathExpression percent(final String id, final IMetric average, final String label, final Duration period) {
        return MathExpression.Builder.create()
                .expression(String.format(RATE_EXPRESSION, id))
                .usingMetrics(Map.of(id, average))
                .label(label)
                .period(period)
                .build();
    }

    /**
     * Searches one of the service's Application Signals dimension sets (e.g. per operation), with
     * one line per match, labeled from its dimensions.
     */
    static MathExpression search(final AppConfig config,
                                 final ServiceConfig service,
                                 final List<String> extraDimensions,
                                 final String metricName,
                                 final String statistic,
                                 final boolean asPercent,
                                 final String label) {
        var dimensions = Stream.concat(
                        Stream.of(ENVIRONMENT_DIMENSION, SERVICE_DIMENSION),
                        extraDimensions.stream())
                .sorted()
                .collect(Collectors.joining(","));
        var terms = String.join(" ",
                String.format(SEARCH_TERM, SERVICE_DIMENSION, service.name()),
                String.format(SEARCH_TERM, ENVIRONMENT_DIMENSION, config.environment()));
        var search = String.format(SEARCH_EXPRESSION, config.observability().applicationSignalsNamespace(),
                dimensions, metricName, terms, statistic, config.observability().periodSeconds());
        return MathExpression.Builder.create()
                .expression(asPercent ? String.format(RATE_EXPRESSION, search) : search)
                .label(label)
                .period(period(config))
                .build();
    }

    static GraphWidget graph(final String title, final String unit, final List<? extends IMetric> metrics) {
        return GraphWidget.Builder.create()
                .title(title)
                .left(List.copyOf(metrics))
                .leftYAxis(YAxisProps.builder()
                        .label(unit)
                        .showUnits(false)
                        .min(0)
                        .build())
                .width(GRAPH_WIDTH)
                .height(GRAPH_HEIGHT)
                .build();
    }

    static TextWidget links(final String markdown) {
        return TextWidget.Builder.create()
                .markdown(markdown)
                .width(TEXT_WIDTH)
                .height(TEXT_HEIGHT)
                .build();
    }

    static String dashboardUrl(final AppConfig config, final String dashboardName) {
        return String.format(DASHBOARD_URL, config.region(), config.region(), dashboardName);
    }

    static String applicationSignalsUrl(final AppConfig config) {
        return String.format(APPLICATION_SIGNALS_URL, config.region(), config.region());
    }
}
