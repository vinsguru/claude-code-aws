package com.vinsguru.netflux.config;

import java.util.List;

public record RegistryConfig(String stackId,
                             List<String> pullAccounts,
                             List<RepositoryConfig> repositories) {
}
