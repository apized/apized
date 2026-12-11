package org.apized.micronaut

import org.apized.micronaut.processor.AnnotationProcessor
import spock.lang.Specification
import spock.lang.Unroll

import javax.tools.Diagnostic
import javax.tools.DiagnosticCollector
import javax.tools.JavaFileObject
import javax.tools.SimpleJavaFileObject
import javax.tools.ToolProvider

class CascadeValidationSpec extends Specification {
  @Unroll
  def 'rejects #mapping cascade #cascade on #member'() {
    given:
    def source = model("@${mapping}(cascade = {CascadeType.REMOVE, CascadeType.${cascade}}) ${member}")

    when:
    def result = compile(source)

    then:
    !result.success
    result.messages.any { it.contains("CascadeType.${cascade}") && it.contains('Sample association') && it.contains('persist related models explicitly') }

    where:
    mapping      | cascade   | member
    'OneToOne'   | 'ALL'     | 'Object address;'
    'OneToMany'  | 'PERSIST' | 'java.util.List<Object> children;'
    'ManyToOne'  | 'PERSIST' | 'Object getParent() { return null; }'
    'ManyToMany' | 'ALL'     | 'java.util.List<Object> links;'
  }

  def 'rejects inherited associations'() {
    when:
    def result = compile('''
      package example;
      import jakarta.persistence.*;
      import org.apized.core.model.*;
      class Parent extends BaseModel { @OneToOne(cascade = CascadeType.PERSIST) Object address; }
      @Apized(layers = {}) class Sample extends Parent { }
    ''')

    then:
    !result.success
    result.messages.any { it.contains('example.Sample association address') && it.contains('CascadeType.PERSIST') }
  }

  def 'rejects an owning many-to-many without an inverse collection'() {
    when:
    def result = compile('''
      package example;
      import jakarta.persistence.*;
      import org.apized.core.model.*;
      class Item extends BaseModel { private String name; }
      @Apized(layers = {}) class Sample extends BaseModel {
        @ManyToMany @JoinTable(name = "sample_items", joinColumns = @JoinColumn(name = "sample_id"), inverseJoinColumns = @JoinColumn(name = "item_id")) java.util.List<Item> items;
      }
    ''')

    then:
    !result.success
    result.messages.any { it.contains('owning many-to-many without an inverse collection') }
  }

  def 'allows an owning many-to-many with an inverse collection'() {
    when:
    def result = compile('''
      package example;
      import jakarta.persistence.*;
      import org.apized.core.model.*;
      class Item extends BaseModel {
        private String name;
        @ManyToMany(mappedBy = "items") java.util.List<Sample> samples;
      }
      @Apized(layers = {}) class Sample extends BaseModel {
        @ManyToMany @JoinTable(name = "sample_items", joinColumns = @JoinColumn(name = "sample_id"), inverseJoinColumns = @JoinColumn(name = "item_id")) java.util.List<Item> items;
      }
    ''')

    then:
    result.success
  }

  def 'allows REMOVE and orphan removal'() {
    when:
    def result = compile(model('@OneToOne(cascade = CascadeType.REMOVE, orphanRemoval = true) Object address;'))

    then:
    result.success
  }

  def 'warns when a model redeclares @Serdeable'() {
    when:
    def result = compile('''
      package example;
      import io.micronaut.serde.annotation.Serdeable;
      import org.apized.core.model.*;
      @Serdeable @Apized(layers = {}) class Sample extends BaseModel { }
    ''')

    then:
    result.success
    result.warnings.any {
      it.contains('example.Sample declares @Serdeable directly') && it.contains('Remove @Serdeable from the model')
    }
  }

  def 'does not warn for a model relying on @Apized'() {
    when:
    def result = compile('''
      package example;
      import org.apized.core.model.*;
      @Apized(layers = {}) class Sample extends BaseModel { }
    ''')

    then:
    result.success
    result.warnings.every { !it.contains('@Serdeable') }
  }

  private static String model(String member) {
    """
      package example;
      import jakarta.persistence.*;
      import org.apized.core.model.*;
      @Apized(layers = {}) class Sample extends BaseModel { ${member} }
    """
  }

  private static Map compile(String source) {
    def compiler = ToolProvider.systemJavaCompiler
    def diagnostics = new DiagnosticCollector<JavaFileObject>()
    def dir = java.nio.file.Files.createTempDirectory('cascade-validation')
    def file = new SimpleJavaFileObject(URI.create('string:///example/Sample.java'), JavaFileObject.Kind.SOURCE) {
      @Override CharSequence getCharContent(boolean ignoreEncodingErrors) { source }
    }
    try {
      def task = compiler.getTask(null, null, diagnostics,
        ['-proc:only', '-classpath', System.getProperty('java.class.path'), '-d', dir.toString(), '-s', dir.toString()], null, [file])
      task.setProcessors([new AnnotationProcessor()])
      def success = task.call()
      [
        success: success,
        messages: diagnostics.diagnostics.findAll { it.kind == Diagnostic.Kind.ERROR }*.getMessage(null),
        warnings: diagnostics.diagnostics.findAll { it.kind == Diagnostic.Kind.WARNING }*.getMessage(null)
      ]
    } finally {
      dir.toFile().deleteDir()
    }
  }
}