#!/bin/sh
# Publish the real plugins and BOM to an isolated repository, then consume them.
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/../.." && pwd)
VERSION=$(awk -F= '/^version=/{print $2; exit}' "$ROOT/gradle.properties")
if [ -z "$VERSION" ]; then echo 'Missing project version' >&2; exit 1; fi
WORK="$ROOT/build/consumer-functional-$$"
trap 'rm -rf "$WORK"' EXIT HUP INT TERM
mkdir -p "$WORK/repo" "$WORK/consumer"
export CONSUMER_TEST_REPO="$WORK/repo"
cat > "$WORK/publish.gradle" <<'GRADLE'
gradle.projectsEvaluated {
  allprojects { p ->
    p.plugins.withId('maven-publish') {
      p.publishing.repositories.maven {
        name = 'ConsumerTest'
        url = p.uri(System.getenv('CONSUMER_TEST_REPO'))
      }
    }
  }
}
GRADLE
"$ROOT/gradlew" -p "$ROOT" -I "$WORK/publish.gradle" \
  :apized-bom:publishAllPublicationsToConsumerTestRepository \
  :micronaut:micronaut-gradle-plugin:publishAllPublicationsToConsumerTestRepository \
  :spring:spring-gradle-plugin:publishAllPublicationsToConsumerTestRepository
# Synthetic modules deliberately isolate platform/consumer behavior from compilation
# and publication of the framework's transitive runtime dependency graph.
for artifact in core micronaut-core micronaut-test micronaut-tracing spring-core spring-test spring-tracing; do
  for version in "$VERSION" 99.0-test; do
    dir="$WORK/repo/org/apized/$artifact/$version"
    mkdir -p "$dir"
    printf '<project xmlns="http://maven.apache.org/POM/4.0.0"><modelVersion>4.0.0</modelVersion><groupId>org.apized</groupId><artifactId>%s</artifactId><version>%s</version><packaging>pom</packaging></project>\n' "$artifact" "$version" > "$dir/$artifact-$version.pom"
  done
done
cat > "$WORK/consumer/settings.gradle" <<'GRADLE'
pluginManagement {
  repositories {
    maven { url = uri(System.getenv('CONSUMER_TEST_REPO')) }
    gradlePluginPortal()
    mavenCentral()
  }
}
rootProject.name = 'consumer-functional'
GRADLE
cat > "$WORK/consumer/build.gradle" <<'GRADLE'
plugins {
  id 'org.apized.micronaut' version "${consumerTestVersion}" apply false
  id 'org.apized.spring' version "${consumerTestVersion}" apply false
}
def engine = System.getenv('CONSUMER_TEST_ENGINE')
apply plugin: "org.apized.${engine}"
repositories {
  maven { url = uri(System.getenv('CONSUMER_TEST_REPO')) }
  mavenCentral()
}
configurations { probe; overridden }
['compileClasspath', 'runtimeClasspath', 'testCompileClasspath', 'testRuntimeClasspath', 'annotationProcessor', 'testAnnotationProcessor'].each { name ->
  configurations.create("verify_${name}") { extendsFrom configurations[name] }
}
dependencies {
  probe platform("org.apized:apized-bom:${System.getenv('CONSUMER_TEST_VERSION')}")
  probe "org.apized:${engine}-tracing"
  overridden platform("org.apized:apized-bom:${System.getenv('CONSUMER_TEST_VERSION')}")
  overridden "org.apized:${engine}-tracing:99.0-test"
  ['implementation', 'testImplementation', 'compileOnly', 'testCompileOnly', 'annotationProcessor', 'testAnnotationProcessor'].each { name ->
    add(name, "org.apized:${engine}-tracing")
  }
}
tasks.register('verifyConsumer') {
  doLast {
    def version = System.getenv('CONSUMER_TEST_VERSION')
    ['implementation', 'compileOnly', 'testCompileOnly', 'annotationProcessor', 'testAnnotationProcessor'].each { name ->
      assert configurations[name].dependencies.any { it.group == 'org.apized' && it.name == 'apized-bom' && it.version == version } : "Missing BOM on $name"
    }
    ['compileClasspath', 'runtimeClasspath', 'testCompileClasspath', 'testRuntimeClasspath', 'annotationProcessor', 'testAnnotationProcessor'].each { name ->
      def isolated = configurations["verify_${name}"].copyRecursive { dep -> dep.group == 'org.apized' && (dep.name == 'apized-bom' || dep.name == "${engine}-tracing") }
      assert isolated.incoming.resolutionResult.allComponents.any { it.moduleVersion?.name == "${engine}-tracing" && it.moduleVersion.version == version } : "Versionless dependency failed on $name"
    }
    assert configurations.probe.resolvedConfiguration.firstLevelModuleDependencies.any { it.moduleName == "${engine}-tracing" && it.moduleVersion == version }
    assert configurations.overridden.resolvedConfiguration.firstLevelModuleDependencies.any { it.moduleName == "${engine}-tracing" && it.moduleVersion == '99.0-test' }
    def repo = repositories.findByName('Apized GitHub Repository')
    assert repo != null
    assert repo.credentials.username == null && repo.credentials.password == null : 'Plugin unexpectedly configured repository credentials'
    println "Verified ${engine} plugin and BOM ${version}"
  }
}
GRADLE
export CONSUMER_TEST_VERSION="$VERSION"
for engine in micronaut spring; do
  export CONSUMER_TEST_ENGINE="$engine"
  "$ROOT/gradlew" -p "$WORK/consumer" -PconsumerTestVersion="$VERSION" --refresh-dependencies verifyConsumer
done
# Repeat against only Maven POM metadata; this catches publication regressions
# hidden by Gradle module metadata without mutating the published repository.
mkdir -p "$WORK/pom-repo"
cp -R "$WORK/repo/." "$WORK/pom-repo/"
find "$WORK/pom-repo" -name '*.module' -delete
export CONSUMER_TEST_REPO="$WORK/pom-repo"
for engine in micronaut spring; do
  export CONSUMER_TEST_ENGINE="$engine"
  "$ROOT/gradlew" -p "$WORK/consumer" -PconsumerTestVersion="$VERSION" --refresh-dependencies verifyConsumer
done
