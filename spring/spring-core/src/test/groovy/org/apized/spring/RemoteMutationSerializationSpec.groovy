package org.apized.spring

import groovy.json.JsonSlurper
import org.apized.core.ApizedConfig
import org.apized.spring.core.WebMvcConfig
import org.apized.spring.federation.RemoteRequestContext
import org.apized.spring.federation.SpringModelClient
import org.apized.spring.server.api.organization.Organization
import org.apized.spring.server.serde.ModelDeserializer
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter
import spock.lang.Specification

class RemoteMutationSerializationSpec extends Specification {
  def 'update transmits touched null and omits untouched values'() {
    given:
    def converter = new MappingJackson2HttpMessageConverter()
    new WebMvcConfig([new ModelDeserializer(Organization)], null).extendMessageConverters([converter])
    def model = new Organization(name: 'unchanged', departments: null)
    model._getModelMetadata().touched.add('departments')

    when:
    def json
    try (def ignored = RemoteRequestContext.openUpdate()) {
      json = new JsonSlurper().parseText(converter.objectMapper.writeValueAsString(model))
    }

    then:
    json.containsKey('departments')
    json.departments == null
    !json.containsKey('name')
    !RemoteRequestContext.active
  }

  def 'request accepts an explicitly null collection and subsequent fields'() {
    given:
    def previousProvider = org.apized.core.context.ApizedContext.provider
    org.apized.core.context.ApizedContext.provider = new org.apized.spring.context.SpringContextProvider()
    def converter = new MappingJackson2HttpMessageConverter()
    def deserializer = new ModelDeserializer(Organization)
    deserializer.@appContext = Stub(org.springframework.context.ApplicationContext) {
      getBeanNamesForType(_ as org.springframework.core.ResolvableType) >> ([] as String[])
    }
    new WebMvcConfig([deserializer], null).extendMessageConverters([converter])

    when:
    def model = converter.objectMapper.readValue('{"departments":null,"name":"updated"}', Organization)

    then:
    model.departments == null
    model.name == 'updated'
    model._getModelMetadata().touched.containsAll(['departments', 'name'])

    cleanup:
    org.apized.core.context.ApizedContext.destroy()
    org.apized.core.context.ApizedContext.provider = previousProvider
  }

  def 'update without touched fields fails before sending'() {
    given:
    def client = new SpringModelClient('http://localhost:1/items', Organization, new MappingJackson2HttpMessageConverter().objectMapper, new ApizedConfig(), null)

    when:
    client.update(UUID.randomUUID(), new Organization(name: 'not tracked'), [])

    then:
    thrown(IllegalArgumentException)
  }
}
