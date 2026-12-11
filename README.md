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

### Where releases are published

`org.apized` artifacts are published to GitHub Packages only — they are not on
Maven Central. A build therefore needs the repository, which the plugins add for
every module they are applied to:

```groovy
repositories {
  maven {
    name = 'apized'
    url = 'https://maven.pkg.github.com/apized/apized'
    credentials {
      username = System.getenv('GITHUB_ACTOR')
      password = System.getenv('GITHUB_TOKEN')
    }
  }
}
```

Reading packages requires a token with the `read:packages` scope. When a module
does not apply an Apized plugin — or when `settings.gradle` declares
`dependencyResolutionManagement` with `PREFER_SETTINGS`, which makes Gradle ignore
project-level repositories — the repository has to be declared in that build
directly.

Three different problems all present as `Could not find org.apized:…`:

1. the token is missing or lacks `read:packages`;
2. the version genuinely does not exist;
3. the version was published moments ago and is still propagating — CI publishes
   on the release tag, so a fresh release can 404 for a while after the tag exists.
   The Gradle plugin marker and the libraries propagate separately, so a consumer
   can resolve the plugin and still fail on the first library it asks for. Both
   clear on retry; expect minutes, not seconds.

Use a real resolution probe when checking, not `dependencies` with `-q`: that
combination can hide a failed task and read as success. Compiling a module and
checking the exit code is reliable.

Gradle's "Searched in" list only names repositories where that artifact was
looked for and not found, so a missing entry does not prove the repository is
absent from the build; inspect `repositories` instead.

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

## OpenAPI generation and generated CRUD types

Generating an OpenAPI document with `micronaut-openapi` requires the `@Apized`
models in a different Gradle module from any handwritten controller that injects
a generated type (`{Model}Service`, `{Model}Repository`, `{Model}Controller`).

With both in one module, compilation fails:

```text
error: Error finalizing type visitor [io.micronaut.openapi.visitor.OpenApiApplicationVisitor]:
  Original element: com.example.TokenController is postponed to the next round!
```

Micronaut postpones a class whose dependencies are generated by an annotation
processor in the same compilation, and `micronaut-openapi` writes the document
at the end of processing, where a pending postponed element aborts the build.
The behavior is not specific to this framework: any processor-generated bean
referenced by a handwritten controller in the same module reproduces it.
Generating earlier or declaring originating elements does not avoid it.

Keep models (and therefore their generated CRUD types) in their own module:

```text
server/
  api/        # @Apized models, migrations; no OpenAPI processor needed
  app/        # depends on api; @Controller classes, micronaut-openapi
```

Handwritten controllers then compile against already-compiled generated types
and OpenAPI generation succeeds. The framework's own test suites do not enable
the OpenAPI processor, so this constraint is not covered by CI.

The processor only documents controllers it compiles, so generated CRUD
endpoints from the model module are absent from the document unless they are
included explicitly:

```java
// app module, next to the OpenAPI definition
@OpenAPIInclude(classes = {ProductController.class, OrderController.class})
public class Application { ... }
```

`@OpenAPIInclude` needs the annotations on the compile classpath:

```groovy
dependencies {
  compileOnly 'io.micronaut.openapi:micronaut-openapi-annotations'
}
```

Without it the generated document contains only the app module's own routes.

### Generating ahead of compilation

With the OpenAPI processor on the annotation processor path, the Gradle plugin
generates the CRUD sources in a pass of its own before `compileJava`. Nothing is
processor-generated during the real compilation, so no controller is postponed,
the OpenAPI document contains the generated endpoints without `@OpenAPIInclude`,
and the module split above is not needed.

This is automatic: it activates when `io.micronaut.openapi` is declared on the
`annotationProcessor` configuration. Control it explicitly with
`-Papized.generateAheadOfCompilation=true|false`. The extra pass only parses
sources, and both tasks stay up to date between builds.

The task it registers is `apizedGenerateSources`. If you must wire it yourself —
an older plugin version, or a build that does not apply this plugin — the four
details that matter are: restrict the pass with `-processor`, feed it only the
original sources, disable generation during the main compile through a
`CommandLineArgumentProvider` (the micronaut plugin replaces `compilerArgs`), and
pass `-Aapized.properties` explicitly because that pass writes elsewhere than
`CLASS_OUTPUT` and would otherwise fall back to the `ANSI` dialect.

## Model annotations

Do not declare `@Serdeable` on an `@Apized` model. `@Apized` already implies it, and
declaring it again makes Micronaut use its own serializer for that model instead of
the framework's, which changes responses: relations are expanded into nested objects
instead of ids, and an empty relation is omitted instead of returned as `[]`. The
annotation processor reports this as a build warning.

## Native images

`micronaut-tracing` ships the reachability metadata Native Image needs for OTLP:

- logs exporter (`io.opentelemetry.exporter.otlp.logs.OtlpGrpcLogExporterBuilder`) and the
  framework appender
- `com.google.protobuf.ExtensionRegistry` and `ExtensionRegistryLite`, which the protobuf
  runtime invokes reflectively when any OTLP message is constructed. This covers the OTLP
  metrics registry, which this module declares as an `api` dependency.

Verified with native builds, a real database and `OTEL_ENABLED=true`, without any
application-side registration:

- metrics: registry initialises and publishes on its push interval
- logs: export is attempted and the payload is serialised
- traces: spans are serialised and export is initiated

The trace check stops at the network boundary — a payload that fails to serialise would
throw a `MissingReflectionRegistrationError` before any connection is attempted, so a
connection failure proves serialisation succeeded. It does not prove delivery into a
backend; treat that as a deployment check.

To verify export paths, point the endpoint at a closed port. A live collector can be
silent — one that ships to a backend and logs nothing about received data makes "no
errors in the application log" a false pass. A closed port turns every signal into a
visible failure, including metrics, which only export on their push interval.

If a future path fails with `MissingReflectionRegistrationError`, the missing class
belongs in this module's `reflect-config.json` rather than in every consumer.

## Developing and releasing

Use Java 25 and the checked-in Gradle 9.9.3 wrapper. `./gradlew publishToMavenLocal`
publishes the modules and BOM locally. CI's existing `./gradlew clean publish`
publishes the BOM alongside the libraries to GitHub Packages; plugin portal
publication runs separately on release tags. Ensure the matching BOM and
libraries are available before consumers use the corresponding plugin version.
