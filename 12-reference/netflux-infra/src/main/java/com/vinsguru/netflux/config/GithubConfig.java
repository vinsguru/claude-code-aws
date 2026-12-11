package com.vinsguru.netflux.config;

public record GithubConfig(String oidcProviderArn,
                           String oidcAudience,
                           String oidcSubject) {
}
