package com.vinsguru.netflux.config;

import java.util.List;

public record DatabaseConfig(String stackId,
                             String instanceConstructId,
                             String instanceIdentifier,
                             String instanceType,
                             String engineFullVersion,
                             String engineMajorVersion,
                             int allocatedStorageGb,
                             int port,
                             String masterUsername,
                             String credentialsSecretConstructId,
                             String credentialsSecretNamePrefix,
                             String securityGroupConstructId,
                             String securityGroupName,
                             String subnetGroupConstructId,
                             String subnetGroupName,
                             String maintenanceDatabase,
                             String caCertsPath,
                             FunctionConfig setup,
                             List<ServiceDatabaseConfig> serviceDatabases) {
}
