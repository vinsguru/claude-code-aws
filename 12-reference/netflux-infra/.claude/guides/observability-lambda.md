# Observability: Lambda

Applies to: every Lambda function that requires observability.

1. Skip infrastructure-level metrics (invocations, duration, errors, throttles, memory used). Lambda publishes them automatically.
2. Confirm the current ADOT Lambda layer ARN for the function's runtime and region against AWS MCP documentation before writing any construct.
3. Attach that layer to the function.
4. Set the function's handler-wrapping environment variable to the ADOT wrapper.
5. Set the OTLP exporter environment variables for traces and metrics.
6. Add the IAM permissions the function needs to publish traces and metrics.
