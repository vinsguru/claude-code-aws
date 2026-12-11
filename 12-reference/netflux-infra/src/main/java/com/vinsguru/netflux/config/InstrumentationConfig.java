package com.vinsguru.netflux.config;

import java.util.List;
import java.util.Map;

public record InstrumentationConfig(String volumeName,
                                    String mountPath,
                                    String initContainerName,
                                    String initImage,
                                    List<String> initCommand,
                                    String initLogStreamPrefix,
                                    String agentContainerName,
                                    String agentImage,
                                    String agentConfigVariable,
                                    String agentManagedPolicy,
                                    String resourceAttributesVariable,
                                    Map<String, String> environment) {
}
