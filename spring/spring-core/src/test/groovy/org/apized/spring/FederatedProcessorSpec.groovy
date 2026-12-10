package org.apized.spring

import org.apized.spring.processor.AnnotationProcessor
import spock.lang.Specification
import spock.lang.TempDir

import javax.tools.Diagnostic
import javax.tools.DiagnosticCollector
import javax.tools.JavaFileObject
import javax.tools.ToolProvider
import java.nio.file.Files
import java.nio.file.Path

class FederatedProcessorSpec extends Specification {
  @TempDir Path tempDir

  def 'invalid federation declarations produce actionable diagnostics'() {
    when:
    def result = compile(source)

    then:
    !result.success
    result.errors.any { it.contains(message) }

    where:
    source | message
    '@Federated("remote") class Item extends BaseModel {}' | '@Federated requires both value and uri'
    '@Federated(uri="/items") class Item extends BaseModel {}' | '@Federated requires both value and uri'
    '@Federated(type="Item") class Item extends BaseModel {}' | '@Federated requires both value and uri'
    '@Federated(value="remote", uri="items") class Item extends BaseModel {}' | '@Federated uri must be a safe absolute'
    '@Federated(value="remote", uri="/items/{id}") class Item extends BaseModel {}' | '@Federated uri must be a safe absolute'
    '@Federated(value="remote", uri="/items/../other") class Item extends BaseModel {}' | '@Federated uri must be a safe absolute'
    '@Federated(value="remote", uri="//host/items") class Item extends BaseModel {}' | '@Federated uri must be a safe absolute'
    '@Federated(value="remote", uri="/items") class Item {}' | '@Federated class must implement Model'
    'class Outer { @Federated static class Item extends BaseModel {} }' | '@Federated requires a top-level class'
    '@Federated(value="remote", uri="/items") class Item extends BaseModel {} class ItemService {}' | '@Federated generated service conflicts with existing'
    '@Federated(value="remote", uri="/items") @Apized class Item extends BaseModel {}' | '@Federated cannot be combined with @Apized'
  }

  def 'bare marker generates deserializer but no service even when service name exists'() {
    when:
    def result = compile('@Federated class Item extends BaseModel {} class ItemService {}')

    then:
    result.success
    Files.exists(tempDir.resolve('generated/example/ItemDeserializer.java'))
    !Files.exists(tempDir.resolve('generated/example/ItemService.java'))
  }

  def 'configured federation generates deserializer and service'() {
    when:
    def result = compile('@Federated(value="remote", uri="/items") class Item extends BaseModel {}')

    then:
    result.success
    Files.exists(tempDir.resolve('generated/example/ItemDeserializer.java'))
    Files.exists(tempDir.resolve('generated/example/ItemService.java'))
  }

  private Map compile(String declaration) {
    def compiler = ToolProvider.systemJavaCompiler
    assert compiler != null : 'Tests require a JDK'
    def diagnostics = new DiagnosticCollector<JavaFileObject>()
    def sourceDir = Files.createDirectories(tempDir.resolve('source/example'))
    def generatedDir = Files.createDirectories(tempDir.resolve('generated'))
    def classesDir = Files.createDirectories(tempDir.resolve('classes'))
    def sourceFile = sourceDir.resolve('Item.java')
    Files.writeString(sourceFile, '''package example;
import org.apized.core.federation.Federated;
import org.apized.core.model.BaseModel;
import org.apized.core.model.Apized;
''' + declaration)
    def manager = compiler.getStandardFileManager(diagnostics, null, null)
    try {
      def task = compiler.getTask(null, manager, diagnostics,
        ['-proc:only', '-classpath', System.getProperty('processorTestClasspath'), '-s', generatedDir.toString(), '-d', classesDir.toString()],
        null, manager.getJavaFileObjects(sourceFile.toFile()))
      task.setProcessors([new AnnotationProcessor()])
      def success = task.call()
      return [success: success, errors: diagnostics.diagnostics.findAll { it.kind == Diagnostic.Kind.ERROR }.collect { it.getMessage(null) }]
    } finally {
      manager.close()
    }
  }
}
