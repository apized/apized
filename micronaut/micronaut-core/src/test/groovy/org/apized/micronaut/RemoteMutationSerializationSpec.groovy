package org.apized.micronaut

import groovy.json.JsonSlurper
import io.micronaut.context.ApplicationContext
import io.micronaut.serde.ObjectMapper
import org.apized.core.ApizedConfig
import org.apized.micronaut.federation.MicronautModelClient
import org.apized.micronaut.federation.RemoteRequestContext
import org.apized.micronaut.server.api.organization.Organization
import spock.lang.Specification

class RemoteMutationSerializationSpec extends Specification {
  def 'update transmits touched null and omits untouched values'() {
    given:
    def context = ApplicationContext.run(['datasources.default.enabled': false, 'flyway.datasources.default.enabled': false])
    def mapper = context.getBean(ObjectMapper)
    def model = new Organization(name: 'unchanged', departments: null)
    model._getModelMetadata().touched.add('departments')

    when:
    def json
    try (def ignored = RemoteRequestContext.openUpdate()) {
      json = new JsonSlurper().parseText(mapper.writeValueAsString(model))
    }

    then:
    json.containsKey('departments')
    json.departments == null
    !json.containsKey('name')
    !RemoteRequestContext.active

    cleanup:
    context?.close()
  }

  def 'request accepts an explicitly null collection and subsequent fields'() {
    given:
    def previousProvider = org.apized.core.context.ApizedContext.provider
    org.apized.core.context.ApizedContext.provider = new org.apized.micronaut.context.MicronautContextProvider()
    def context = ApplicationContext.run(['datasources.default.enabled': false, 'flyway.datasources.default.enabled': false])
    def mapper = context.getBean(ObjectMapper)

    when:
    def model = mapper.readValue('{"departments":null,"name":"updated"}', Organization)

    then:
    model.departments == null
    model.name == 'updated'
    model._getModelMetadata().touched.containsAll(['departments', 'name'])

    cleanup:
    org.apized.core.context.ApizedContext.destroy()
    org.apized.core.context.ApizedContext.provider = previousProvider
    context?.close()
  }

  def 'update without touched fields fails before sending'() {
    given:
    def context = ApplicationContext.run(['datasources.default.enabled': false, 'flyway.datasources.default.enabled': false])
    def client = new MicronautModelClient('http://localhost:1/items', Organization, context.getBean(ObjectMapper), new ApizedConfig(), null)

    when:
    client.update(UUID.randomUUID(), new Organization(name: 'not tracked'), [])

    then:
    thrown(IllegalArgumentException)

    cleanup:
    context?.close()
  }
}
