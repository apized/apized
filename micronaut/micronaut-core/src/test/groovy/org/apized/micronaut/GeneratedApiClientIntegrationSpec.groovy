package org.apized.micronaut

import io.micronaut.context.ApplicationContext
import io.micronaut.runtime.server.EmbeddedServer
import io.micronaut.serde.ObjectMapper
import org.apized.core.ApizedConfig
import org.apized.core.security.model.User
import org.apized.micronaut.federation.MicronautModelClient
import org.apized.micronaut.server.api.address.Address
import org.apized.micronaut.server.api.organization.Billing
import org.apized.micronaut.server.api.organization.Organization
import org.apized.test.integration.mocks.AbstractUserResolverMock
import spock.lang.Specification

class GeneratedApiClientIntegrationSpec extends Specification {
  def 'client creates and reads a generated organization and rejects unprivileged identities'() {
    given:
    def previousProvider = org.apized.core.context.ApizedContext.provider
    def server = ApplicationContext.builder().defaultEnvironments('test').run(EmbeddedServer)
    def mapper = server.applicationContext.getBean(ObjectMapper)
    def resolver = server.applicationContext.getBean(AbstractUserResolverMock)
    def admin = new User(id: UUID.randomUUID(), permissions: ['*'])
    def other = new User(id: UUID.randomUUID(), permissions: [])
    resolver.users[admin.id] = admin
    resolver.users[other.id] = other
    def url = "http://localhost:${server.port}/organizations"
    def client = new MicronautModelClient<Organization>(url, Organization, mapper, new ApizedConfig(token: admin.id.toString()), null)
    def denied = new MicronautModelClient<Organization>(url, Organization, mapper, new ApizedConfig(token: other.id.toString()), null)
    def anonymous = new MicronautModelClient<Organization>(url, Organization, mapper, new ApizedConfig(token: ''), null)
    def model = new Organization(name: 'Generated client organization', billing: new Billing(companyName: 'Example Ltd', vatNumber: 'PT123456789', address: new Address(line1: 'Street', city: 'City', postalCode: '3000', country: 'PT')))

    when:
    def created = client.create(model, [])
    def fetched = client.get(created.id, [])

    then:
    created.id != null
    fetched.id == created.id
    fetched.name == 'Generated client organization'

    when:
    denied.get(created.id, [])

    then:
    def forbidden = thrown(IOException)
    forbidden.message.contains('403')

    when:
    anonymous.get(created.id, [])

    then:
    def missing = thrown(IOException)
    missing.message.contains('401') || missing.message.contains('403')

    cleanup:
    server?.close()
    org.apized.core.context.ApizedContext.destroy()
    org.apized.core.context.ApizedContext.provider = previousProvider
  }
}
