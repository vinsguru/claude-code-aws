package com.vinsguru.netflux;

import com.vinsguru.netflux.config.AppConfig;
import org.junit.jupiter.api.Test;
import software.amazon.awscdk.assertions.Match;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

class DataStackTest {

    private final AppConfig config = TestApps.devConfig();

    @Test
    void createsSharedSingleAzInstanceWithoutBackupsOrDatabaseName() {
        var template = TestApps.template(TestApps.devApp(), config.database().stackId());

        template.resourceCountIs("AWS::RDS::DBInstance", 1);
        template.hasResourceProperties("AWS::RDS::DBInstance", Map.of(
                "DBInstanceClass", String.format("db.%s", config.database().instanceType()),
                "EngineVersion", config.database().engineFullVersion(),
                "MultiAZ", false,
                "StorageEncrypted", true,
                "BackupRetentionPeriod", 0,
                "DeleteAutomatedBackups", true,
                "DeletionProtection", false,
                "PubliclyAccessible", false,
                "DBName", Match.absent()));
        template.hasResource("AWS::RDS::DBInstance", Map.of("DeletionPolicy", "Delete"));
    }

    @Test
    void createsOneSecretPerServiceDatabase() {
        var template = TestApps.template(TestApps.devApp(), config.database().stackId());

        template.resourceCountIs("AWS::SecretsManager::Secret", 1 + config.database().serviceDatabases().size());
        config.database().serviceDatabases()
                .forEach(serviceDatabase -> {
                    template.hasResourceProperties("AWS::SecretsManager::Secret", Map.of(
                            "GenerateSecretString", Match.objectLike(Map.of(
                                    "GenerateStringKey", "password",
                                    "SecretStringTemplate", Map.of("Fn::Join", List.of("", List.of(
                                            "{\"jdbcurl\":\"jdbc:postgresql://",
                                            Match.anyValue(),
                                            String.format(":%d/%s\",\"username\":\"%s\"}",
                                                    config.database().port(), serviceDatabase.databaseName(), serviceDatabase.username()))))))));
                    template.hasResourceProperties("AWS::SSM::Parameter", Map.of(
                            "Name", serviceDatabase.secretArnParameter().name()));
                });
        template.allResources("AWS::SecretsManager::Secret", Map.of("DeletionPolicy", "Delete"));
    }

    @Test
    void runsDatabaseSetupInsideVpcAfterNat() {
        var app = TestApps.devApp();
        var template = TestApps.template(app, config.database().stackId());

        template.hasResourceProperties("AWS::Lambda::Function", Map.of(
                "FunctionName", config.database().setup().functionName(),
                "VpcConfig", Match.objectLike(Map.of("SubnetIds", Match.anyValue()))));
        template.hasResourceProperties("AWS::CloudFormation::CustomResource", Map.of(
                "Databases", config.database().serviceDatabases()
                        .stream()
                        .map(serviceDatabase -> Map.of(
                                "DatabaseName", serviceDatabase.databaseName(),
                                "SecretArn", Match.anyValue()))
                        .toList()));
        template.hasResourceProperties("AWS::EC2::SecurityGroupIngress", Map.of(
                "Description", "Database setup Lambda to RDS",
                "FromPort", config.database().port()));

        var dependencies = TestApps.stack(app, config.database().stackId()).getDependencies();
        assertTrue(dependencies.contains(TestApps.stack(app, config.nat().stackId())));
    }
}
