package org.apized.spring

import groovy.json.JsonSlurper
import org.apized.core.ApizedConfig
import org.apized.spring.core.WebMvcConfig
import org.apized.spring.federation.RemoteRequestContext
import org.apized.spring.federation.SpringModelClient
import org.apized.spring.server.api.organization.Organization
import org.apized.spring.server.serde.ModelDeserializer
import tools.jackson.databind.json.JsonMapper
import spock.lang.Specification

class RemoteMutationSerializationSpec extends Specification {
  def 'update transmits touched null and omits untouched values'() {
    given:
    def mapper = JsonMapper.builder()
      .addModule(new WebMvcConfig().apizedModelModule([new ModelDeserializer(Organization)], null))
      .build()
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
  }

  def 'update without touched fields fails before sending'() {
    given:
    def client = new SpringModelClient('http://localhost:1/items', Organization, new JsonMapper(), new ApizedConfig(), null)

    when:
    client.update(UUID.randomUUID(), new Organization(name: 'not tracked'), [])

    then:
    thrown(IllegalArgumentException)
  }
}
