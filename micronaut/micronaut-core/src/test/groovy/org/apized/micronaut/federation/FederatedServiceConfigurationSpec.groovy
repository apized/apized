package org.apized.micronaut.federation

import org.apized.core.ApizedConfig
import org.apized.core.FederationConfig
import spock.lang.Specification
import spock.lang.Unroll

class FederatedServiceConfigurationSpec extends Specification {
  @Unroll
  def "missing federation base URL is rejected: #description"() {
    given:
    def config = new ApizedConfig(federation: federation)

    when:
    MicronautFederatedModelService.resolveModelUrl(config, 'catalog', '/items')

    then:
    def failure = thrown(IllegalStateException)
    failure.message == 'Missing federation base URL for alias: catalog'

    where:
    description      | federation
    'null map'       | null
    'missing alias'  | [:]
    'null base URL'  | [catalog: new FederationConfig()]
    'blank base URL' | [catalog: new FederationConfig(baseUrl: '  ')]
  }

  @Unroll
  def "model path is joined to base URL #baseUrl"() {
    given:
    def config = new ApizedConfig(federation: [catalog: new FederationConfig(baseUrl: baseUrl)])

    expect:
    MicronautFederatedModelService.resolveModelUrl(config, 'catalog', '/items') == expected

    where:
    baseUrl                          || expected
    'https://example.com'            || 'https://example.com/items'
    'https://example.com/'           || 'https://example.com/items'
    'https://example.com/api///'     || 'https://example.com/api/items'
    'http://example.com:8080/api'    || 'http://example.com:8080/api/items'
  }

  @Unroll
  def "invalid federation base URL is rejected: #baseUrl"() {
    given:
    def config = new ApizedConfig(federation: [catalog: new FederationConfig(baseUrl: baseUrl)])

    when:
    MicronautFederatedModelService.resolveModelUrl(config, 'catalog', '/items')

    then:
    def failure = thrown(IllegalStateException)
    failure.message == 'Invalid federation base URL for alias: catalog'
    if (malformed) {
      assert failure.cause instanceof IllegalArgumentException
    }

    where:
    baseUrl                         | malformed
    'https://example.com/bad path'  | true
    '/relative'                     | false
    'ftp://example.com'             | false
    'https:///missing-host'         | false
    'https://user@example.com'      | false
    'https://example.com?query=x'   | false
    'https://example.com#fragment'  | false
  }
}
