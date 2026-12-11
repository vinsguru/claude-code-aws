# Observability: ECS Fargate

Applies to: every Fargate service that requires observability.

1. Confirm the current ADOT auto-instrumentation image tag and CloudWatch Agent image tag against AWS MCP documentation before writing any construct.
2. Add a shared volume to the task definition for the instrumentation agent.
3. Add an init container that copies the language-appropriate ADOT agent into that volume, then exits.
4. Add a CloudWatch Agent sidecar container to the task definition, configured to collect Application Signals traces and metrics.
   * Add a `drop` rule under `logs.metrics_collected.application_signals.rules` that matches the `Operation` dimension to `GET {health check path}`, reading the path from config.
   * This drops health check metrics only. The X-Ray sampling rule drops their traces.
5. Mount the shared volume into the main application container.
6. Set the main container's language-specific auto-instrumentation environment variable (e.g. `JAVA_TOOL_OPTIONS` for Java) to load the agent from the mounted volume.
7. Set the OTLP exporter environment variables on the main container, pointing at the CloudWatch Agent's local endpoint.
8. Enable the main container's runtime metrics separately from its trace exporter.
   * Confirm the exact environment variable split against AWS MCP documentation.
   * Keep runtime metrics on even when the generic metrics exporter is off. They use a separate setting.
9. Make the main container depend on the init container succeeding and the CloudWatch Agent starting, in that order.
10. Add the IAM managed policies the CloudWatch Agent needs to the task role.
