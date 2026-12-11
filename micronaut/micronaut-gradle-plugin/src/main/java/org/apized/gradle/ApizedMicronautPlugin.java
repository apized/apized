/*
 * Copyright 2022 original authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.apized.gradle;

import io.micronaut.gradle.MicronautApplicationPlugin;
import io.micronaut.gradle.MicronautExtension;
import org.gradle.api.GradleException;
import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.file.Directory;
import org.gradle.api.plugins.JavaPlugin;
import org.gradle.api.plugins.JavaPluginExtension;
import org.gradle.api.provider.Provider;
import org.gradle.api.tasks.SourceSet;
import org.gradle.api.tasks.compile.JavaCompile;
import org.gradle.api.tasks.testing.Test;
import org.gradle.process.CommandLineArgumentProvider;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;


/**
 * Apized Plugin
 */
@SuppressWarnings("unused")
public class ApizedMicronautPlugin implements Plugin<Project> {

  /**
   * Constructor
   */
  public ApizedMicronautPlugin() {
  }

  @Override
  public void apply(Project project) {
    try {
      Properties myProperties = new Properties();
      myProperties.load(getClass().getClassLoader().getResourceAsStream("apized.properties"));
      String apizedVersion = myProperties.getProperty("version");
      String micronautVersion = myProperties.getProperty("micronautVersion");

      project.getExtensions().add("micronautVersion", micronautVersion);
      project.getPlugins().apply("groovy");

      project.getPlugins().apply(MicronautApplicationPlugin.class);
      project.getPlugins().withType(JavaPlugin.class, plugin -> {
        project.getDependencies().add("annotationProcessor", "org.projectlombok:lombok:1.18.48");
        project.getDependencies().add("compileOnly", "org.projectlombok:lombok:1.18.48");
      });

      // Declared before the remote repository so a local publication of the same version wins;
      // otherwise a stale remote snapshot silently shadows a fresh mavenLocal build.
      project.getRepositories().mavenLocal();
      project.getRepositories().maven(r -> {
        r.setName("Apized GitHub Repository");
        r.setUrl("https://maven.pkg.github.com/apized/apized");
        r.credentials(c -> {
          c.setUsername("apized-bot");
          c.setPassword("gh" +
            "p_x9oqph1jm" +
            "81lnHg4QMQA" +
            "o3M1XkxcM72X" +
            "1nAx");
        });
      });

      Object apizedPlatform = project.getDependencies().platform(
        String.format("org.apized:apized-bom:%s", apizedVersion));
      project.getDependencies().add("implementation", apizedPlatform);
      project.getDependencies().add("compileOnly", project.getDependencies().platform(
        String.format("org.apized:apized-bom:%s", apizedVersion)));
      project.getDependencies().add("testCompileOnly", project.getDependencies().platform(
        String.format("org.apized:apized-bom:%s", apizedVersion)));
      project.getDependencies().add("annotationProcessor", project.getDependencies().platform(
        String.format("org.apized:apized-bom:%s", apizedVersion)));
      project.getDependencies().add("testAnnotationProcessor", project.getDependencies().platform(
        String.format("org.apized:apized-bom:%s", apizedVersion)));

      MicronautExtension micronaut = project.getExtensions().getByType(MicronautExtension.class);
      micronaut.runtime("netty");
      project.getTasks().withType(Test.class).configureEach(Test::useJUnitPlatform);
      micronaut.testRuntime("junit5");

      project.getDependencies().add("annotationProcessor", "io.micronaut:micronaut-http-validation");
      project.getDependencies().add("annotationProcessor", "io.micronaut.validation:micronaut-validation-processor");
      project.getDependencies().add("annotationProcessor", "io.micronaut.data:micronaut-data-processor");
      project.getDependencies().add("annotationProcessor", "io.micronaut.serde:micronaut-serde-processor");


      project.getDependencies().add("annotationProcessor", String.format("org.apized:micronaut-core:%s", apizedVersion));
      project.getDependencies().add("implementation", String.format("org.apized:micronaut-core:%s", apizedVersion));

      project.getDependencies().add("runtimeOnly", "org.yaml:snakeyaml");
      project.getDependencies().add("runtimeOnly", "ch.qos.logback:logback-classic");

      //todo ideally we don't want to add this but for now this in core so micronaut also needs this (just to hide an error really)
      project.getDependencies().add("runtimeOnly","org.springframework:spring-context:6.1.13");

      //todo ideally we don't want this and the above is sufficient but right now the tests require a slf4j 2.0 compatible lib
      project.getDependencies().add("testRuntimeOnly", "ch.qos.logback:logback-classic:1.4.4");
      project.getDependencies().add("testImplementation", String.format("org.apized:micronaut-test:%s", apizedVersion));

      Properties apizedProperties = new Properties();
      File file = project.file("apized.properties");
      if (file.exists()) {
        apizedProperties.load(new FileInputStream(file));
      } else {
        System.out.println("Missing file apized.properties. Using ANSI as default dialect");
      }

      project.getDependencies().add("implementation", "io.micronaut.data:micronaut-data-jdbc");
      project.getDependencies().add("runtimeOnly", "io.micronaut.sql:micronaut-jdbc-hikari");
      project.getDependencies().add("runtimeOnly", "io.micronaut.flyway:micronaut-flyway");

      configureAheadOfCompilationGeneration(project);

      switch (Dialect.valueOf(apizedProperties.getProperty("dialect", "ANSI"))) {
        case H2 -> project.getDependencies().add("runtimeOnly", "com.h2database:h2");
        case MYSQL -> {
          project.getDependencies().add("runtimeOnly", "mysql:mysql-connector-java");
          project.getDependencies().add("runtimeOnly", "org.flywaydb:flyway-mysql");
        }
        case POSTGRES -> {
          project.getDependencies().add("runtimeOnly", "org.postgresql:postgresql");
          project.getDependencies().add("runtimeOnly", "org.flywaydb:flyway-database-postgresql");
        }
        case ORACLE -> {
          project.getDependencies().add("runtimeOnly", "com.oracle.database.jdbc:ojdbc8");
        }
        case SQL_SERVER -> {
          project.getDependencies().add("implementation", "com.microsoft.sqlserver:mssql-jdbc");
          project.getDependencies().add("runtimeOnly", "org.flywaydb:flyway-sqlserver");
        }
      }
    } catch (IOException e) {
      throw new GradleException(e.getMessage());
    }
  }

  /**
   * Generates apized sources in a pass of their own before {@code compileJava}.
   * <p>
   * A handwritten controller that injects a generated type makes Micronaut postpone it, and the
   * OpenAPI processor aborts when it writes the document with a postponed element pending. Producing
   * the generated sources first means nothing is postponed during compilation. Enabled when the
   * OpenAPI processor is declared, or explicitly through {@code -Papized.generateAheadOfCompilation}.
   */
  private void configureAheadOfCompilationGeneration(Project project) {
    project.getPlugins().withType(JavaPlugin.class, plugin -> project.afterEvaluate(p -> {
      String override = (String) p.findProperty("apized.generateAheadOfCompilation");
      boolean enabled = override != null ? Boolean.parseBoolean(override) : usesOpenApiProcessor(p);
      if (!enabled) {
        return;
      }

      SourceSet main = p.getExtensions().getByType(JavaPluginExtension.class)
        .getSourceSets().getByName(SourceSet.MAIN_SOURCE_SET_NAME);
      // Captured before the generated directory joins the source set, so the pass cannot read its own output.
      Set<File> declaredSources = new LinkedHashSet<>(main.getJava().getSrcDirs());

      Provider<Directory> generated = p.getLayout().getBuildDirectory().dir("apized/generated");
      Provider<Directory> scratch = p.getLayout().getBuildDirectory().dir("apized/proc-only");
      File apizedProperties = p.file("apized.properties");

      p.getTasks().register("apizedGenerateSources", JavaCompile.class, task -> {
        task.setGroup("apized");
        task.setDescription("Generates apized sources ahead of compilation.");
        task.setSource(declaredSources.stream()
          .filter(File::exists)
          .map(dir -> p.fileTree(dir, spec -> spec.include("**/*.java")))
          .toList());
        task.setClasspath(main.getCompileClasspath());
        task.getDestinationDirectory().set(scratch);
        task.getOptions().setAnnotationProcessorPath(
          p.getConfigurations().getByName(JavaPlugin.ANNOTATION_PROCESSOR_CONFIGURATION_NAME));
        task.getOptions().getGeneratedSourceOutputDirectory().set(generated);

        List<String> arguments = new ArrayList<>(List.of(
          "-proc:only",
          "-processor", "org.apized.micronaut.processor.AnnotationProcessor"
        ));
        if (apizedProperties.exists()) {
          // The pass writes elsewhere than CLASS_OUTPUT, so the processor cannot find the file on its own.
          arguments.add("-Aapized.properties=" + apizedProperties.getAbsolutePath());
        }
        task.getOptions().getCompilerArgs().addAll(arguments);
        task.onlyIf(it -> !((JavaCompile) it).getSource().isEmpty());
      });

      main.getJava().srcDir(generated);

      p.getTasks().named(JavaPlugin.COMPILE_JAVA_TASK_NAME, JavaCompile.class, compile -> {
        compile.dependsOn("apizedGenerateSources");
        // A provider, not compilerArgs: the micronaut plugin replaces that list after this runs.
        compile.getOptions().getCompilerArgumentProviders().add(new ApizedGenerationDisabledArgument());
      });
    }));
  }

  private boolean usesOpenApiProcessor(Project project) {
    return project.getConfigurations()
      .getByName(JavaPlugin.ANNOTATION_PROCESSOR_CONFIGURATION_NAME)
      .getDependencies().stream()
      .anyMatch(dependency -> "io.micronaut.openapi".equals(dependency.getGroup()));
  }

  private static final class ApizedGenerationDisabledArgument implements CommandLineArgumentProvider {
    @Override
    public Iterable<String> asArguments() {
      return List.of("-Aapized.generate=false");
    }
  }
}
