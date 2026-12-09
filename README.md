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
The plugins provide their built-in GitHub Packages authentication. You may
configure the existing repository with your own credentials if needed; never
commit personal credentials.

Maven consumers can import `org.apized:apized-bom` as a `pom` with `import`
scope in `dependencyManagement`, using the corresponding Apized release
version, then declare modules without versions.

## Micronaut relationship cascade restriction

For Micronaut `@Apized` models, `CascadeType.PERSIST` and `CascadeType.ALL` are
not supported on JPA relationship annotations. The annotation processor rejects
these values because Micronaut Data and Apized's execution plan can both persist
nested entities or join rows. This is a breaking change for existing models that
use either value, including in an array of cascade options.

Remove `PERSIST` or `ALL` from those relationships and let Apized's generated
service manage nested persistence. If cascading deletion is required, configure
`CascadeType.REMOVE` explicitly; `orphanRemoval` remains a separate option.
Review application behavior and test migrations before upgrading. This restriction
is specific to the Micronaut engine; it does not apply to Spring.

For the same reason, a Micronaut `@Apized` model with an owning many-to-many
(`@ManyToMany` without `mappedBy`) must declare an inverse collection on the related
model, `@ManyToMany(mappedBy = "<field>")`. The annotation processor rejects the model
otherwise, because the generated proxy resolves the collection through that inverse and
cannot do so without it. Spring does not have this restriction.

Collection-valued relationships are supported as `List`; other collection types are not
yet supported for `@Apized` associations.

Removing these cascades also changes direct repository cascading for updated models; verify the behavior of `REMOVE` and `orphanRemoval` for your relationships.

## Typed remote model services (experimental, Micronaut)

In addition to existing field-level nested-read federation, applications can explicitly
implement a `MicronautFederatedModelService<T>` for remote CRUD. Its protected constructor
accepts the full remote collection URL, model class, injected Micronaut `ObjectMapper`,
`ApizedConfig`, and federation alias (or an empty alias for the global token). The alias
selects configured headers and query parameters; the URL is supplied explicitly. Implement
`getType()` and register the concrete service as a bean. `@Federated` metadata does not
currently generate or register services, and Spring has no typed client implementation.

Remote calls use service credentials, not the current caller's identity. Restrict those
credentials, authorize the calling operation locally and remotely, and verify field
projection against the real upstream service. Remote writes are independent HTTP requests:
they do not participate in local execution plans, cascades or transactions. Bulk operations,
unbounded lists and bypassing automatic filters are not supported; use paginated lists.
The existing `@Federation` nested-read behavior is unchanged. The typed client remains
experimental: test it with the target model and server, particularly expanded relationships,
search/sort binding, caller authorization and upstream failures. Some search values (including
commas and operator characters) cannot be represented safely and are rejected.

Run the focused checks with `./gradlew :micronaut:micronaut-core:federationTest`.
The real generated-API/PostgreSQL test is `./gradlew
:micronaut:micronaut-core:federationIntegrationTest`; it requires Docker and Java 21.
For Docker daemons rejecting the Testcontainers client's older API, pass
`-PdockerApiVersion=1.40` and configure `DOCKER_HOST` if needed.

## Developing and releasing

Use Java 25 and the checked-in Gradle 9.9.3 wrapper. `./gradlew publishToMavenLocal`
publishes the modules and BOM locally. CI's existing `./gradlew clean publish`
publishes the BOM alongside the libraries to GitHub Packages; plugin portal
publication runs separately on release tags. Ensure the matching BOM and
libraries are available before consumers use the corresponding plugin version.
