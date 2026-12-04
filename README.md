[![CI/CD](https://github.com/apized/apized/actions/workflows/cicd.yml/badge.svg)](https://github.com/apized/apized/actions/workflows/cicd.yml)

# Apized

[Apized](https://apized.org) is modern JVM-based framework designed to make API development easier. It aims to give
developers more time to focus on model definition and business logic implementation by automatically providing the
underlying implementations to easily create a rich REST API.

By adopting apized your API will provide:

- [Enhanced REST endpoints](https://github.com/apized/apized/wiki/Feature:-Enhanced-REST-endpoints)
- [Audit trail](https://github.com/apized/apized/wiki/Feature:-Audit-trail)
- [Event publishing](https://github.com/apized/apized/wiki/Feature:-Event-publishing)
- [Behaviours](https://github.com/apized/apized/wiki/Feature:-Behaviours)
- [OpenAPI documentation](https://github.com/apized/apized/wiki/Feature:-OpenAPI-documentation) (optional)
- [Security](https://github.com/apized/apized/wiki/Feature:-Security) (optional)
- [Federation](https://github.com/apized/apized/wiki/Feature:-Federation) (optional)

and will run on top of:

- [Micronaut](https://github.comhttps://github.com/apized/apized/wiki/Engine:-Micronaut) (default)
- [Spring Boot](https://github.comhttps://github.com/apized/apized/wiki/Engine:-Spring-Boot) (planned)

<!-- For more information on using Apized see the documentation at [apized.org](https://apized.org). -->

## Example applications

Example applications can be found [here](https://github.com/apized/samples).

## Dependency versions and repositories

The Micronaut and Spring Gradle plugins import `org.apized:apized-bom` at the
plugin's version and add the Apized GitHub Packages repository:

```groovy
plugins {
  id 'org.apized.micronaut' version '<apized-version>'
}

dependencies {
  implementation 'org.apized:micronaut-tracing' // optional, not added by the plugin
}
```

The Spring plugin (`org.apized.spring`) similarly supports versionless
`org.apized:spring-tracing`. Both plugins continue to add their engine's core
and test modules; other modules remain opt-in. The BOM contains only modules
released from this repository, not independently versioned `apized-auth` or
third-party dependencies. It uses ordinary Gradle platform constraints: Gradle
conflict resolution and explicit strict constraints can select different
versions, which may not be compatible. Use the same release version for the
plugin and BOM; this facility is available only in releases containing it.
The plugins add the GitHub Packages repository without credentials. If your
packages require authentication, configure that existing repository in your
consumer build using environment variables or Gradle properties; for example:

```groovy
repositories.named('Apized GitHub Repository') {
  credentials {
    username = providers.environmentVariable('GITHUB_ACTOR').orNull
    password = providers.environmentVariable('GITHUB_TOKEN').orNull
  }
}
```

Use a credential with the minimum required package-read permissions and never
commit it. Other dependencies may require additional repositories such as
`mavenCentral()`.

Maven consumers can import `org.apized:apized-bom` as a `pom` with `import`
scope in `dependencyManagement`, using the corresponding Apized release
version, then declare modules without versions.

## Developing and releasing

Use Java 21 and the checked-in Gradle 8.10.1 wrapper. `./gradlew publishToMavenLocal`
publishes the modules and BOM locally. CI's existing `./gradlew clean publish`
publishes the BOM alongside the libraries to GitHub Packages; plugin portal
publication runs separately on release tags. Ensure the matching BOM and
libraries are available before consumers use the corresponding plugin version.
