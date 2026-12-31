# 04-plan

> WAMS planning modules: workforce, dispatch field, APS and maintenance supply.

## Maven dependency

Packages of this repository are published to GitHub Packages, only for release versions (no `-SNAPSHOT`).
For a `-SNAPSHOT`, build locally with `mvn clean install -DskipTests`.

1. Create a personal access token (classic) with the `read:packages` scope and add it to `~/.m2/settings.xml`. Never commit it.

```xml
<settings>
    <servers>
        <server>
            <id>isygo-it-github-01-wams-stack</id>
            <username>YOUR_GITHUB_USERNAME</username>
            <password>YOUR_GITHUB_TOKEN</password>
        </server>
        <server>
            <id>isygo-it-github-02-wams-core</id>
            <username>YOUR_GITHUB_USERNAME</username>
            <password>YOUR_GITHUB_TOKEN</password>
        </server>
        <server>
            <id>isygo-it-github-04-plan</id>
            <username>YOUR_GITHUB_USERNAME</username>
            <password>YOUR_GITHUB_TOKEN</password>
        </server>
    </servers>
</settings>
```

2. Declare the repositories in your `pom.xml` (the dependencies of this project come from the other ones):

```xml
<repositories>
    <repository>
        <id>isygo-it-github-01-wams-stack</id>
        <url>https://maven.pkg.github.com/isygo-dev/01-wams-stack</url>
    </repository>
    <repository>
        <id>isygo-it-github-02-wams-core</id>
        <url>https://maven.pkg.github.com/isygo-dev/02-wams-core</url>
    </repository>
    <repository>
        <id>isygo-it-github-04-plan</id>
        <url>https://maven.pkg.github.com/isygo-dev/04-plan</url>
    </repository>
</repositories>
```

3. Add the dependency, with the release version you need:

```xml
<dependency>
    <groupId>eu.isygo-it.services</groupId>
    <artifactId>workforce-shared</artifactId>
    <version>PLAN-1.0.261228-T0840</version>
</dependency>
```

## Use in your application

### Access
This repository's packages are read with a GitHub token. If the repository is private, ask its owner for read access first.

### Choose a module
Modules: `workforce`, `dispatch-field`, `aps`, `maintenance-supply`.

| Suffix | Content | Use it when |
|---|---|---|
| `-jpa` | entities and repositories | you only need the data model |
| `-shared` | API interfaces, DTOs, enums, exceptions | you call the service from another application |
| `-starter-parent` | controllers, services, mappers, security | you build the service itself |
| `-starter-ui` | Vaadin screens | you build the web UI |

### Build a service
Use `service-stack-parent` (from `01-wams-stack`, see its README) as your parent, then add the module:

```xml
<dependency>
    <groupId>eu.isygo-it.services</groupId>
    <artifactId><module>-starter-parent</artifactId>
    <version>PLAN-1.0.261228-T0840</version>
</dependency>
```

The libraries are not auto-configured. Keep your main class in package `eu.isygoit` and declare:

```java
package eu.isygoit;

@SpringBootApplication
@EnableFeignClients
@EnableConfigurationProperties
@ConfigurationPropertiesScan
@EntityScan(basePackages = {"eu.isygoit.model"})
@EnableJpaRepositories(basePackages = {"eu.isygoit.repository"},
        excludeFilters = {@ComponentScan.Filter(IgnoreRepository.class)})
@PropertySource(encoding = "UTF-8", value = {"classpath:i18n/messages.properties"})
public class MyServiceStarter extends ServiceStarter {

    protected MyServiceStarter(ApplicationContextService applicationContextService, IApiExtractor apiExtractor) {
        super(applicationContextService, apiExtractor);
    }

    public static void main(String[] args) {
        SpringApplication.run(MyServiceStarter.class, args);
    }
}
```

Your application must also provide its own settings (datasource, Kafka, Eureka, config server) and the infrastructure behind them. The applications under `10-starter-test` are working references to copy from.
