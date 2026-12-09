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
    def server = ApplicationContext.builder().properties(['apized.federation.remote-test.base-url': 'http://localhost:1']).defaultEnvironments('test').run(EmbeddedServer)
    def mapper = server.applicationContext.getBean(ObjectMapper)
    def resolver = server.applicationContext.getBean(AbstractUserResolverMock)
    def admin = new User(id: UUID.randomUUID(), permissions: ['*'])
    def other = new User(id: UUID.randomUUID(), permissions: [])
    resolver.users[admin.id] = admin
    resolver.users[other.id] = other
    def security = org.apized.core.context.ApizedContext.getSecurity()
    security.setAuthenticated(admin, admin.id.toString())
    def config = server.applicationContext.getBean(ApizedConfig)
    config.federation['remote-test'].setBaseUrl("http://localhost:${server.port}")
    def generated = server.applicationContext.getBean(RemoteOrganizationService)
    assert server.applicationContext.getBean(io.micronaut.core.type.Argument.of(org.apized.core.mvc.ModelService, RemoteOrganization)).is(generated)
    def url = "http://localhost:${server.port}/organizations"
    def client = new MicronautModelClient<Organization>(url, Organization, mapper, new ApizedConfig(token: admin.id.toString()), null)
    def denied = new MicronautModelClient<Organization>(url, Organization, mapper, new ApizedConfig(token: other.id.toString()), null)
    def anonymous = new MicronautModelClient<Organization>(url, Organization, mapper, new ApizedConfig(token: ''), null)
    def model = new RemoteOrganization(name: 'Generated client organization', billing: new Billing(companyName: 'Example Ltd', vatNumber: 'PT123456789', address: new Address(line1: 'Street', city: 'City', postalCode: '3000', country: 'PT')))

    when:
    def created = generated.create(model)
    def fetched = generated.get(created.id)

    then:
    created.id != null
    fetched.id == created.id
    fetched.name == 'Generated client organization'
    generated.get(created.id).name == 'Generated client organization'
    client.get(created.id, []).name == 'Generated client organization'

    when:
    security.setAuthenticated(other, other.id.toString())
    def forbiddenModel = new RemoteOrganization(name: 'Forbidden change', billing: model.billing)
    forbiddenModel._getModelMetadata().touched.add('name')
    generated.update(created.id, forbiddenModel)

    then:
    def forbiddenMutation = thrown(IllegalStateException)
    forbiddenMutation.cause.message.contains('403')

    when:
    security.setAuthenticated(admin, admin.id.toString())
    def unchanged = generated.get(created.id)

    then:
    unchanged.name == 'Generated client organization'

    when:
    security.setAuthenticated(other, other.id.toString())
    generated.get(created.id)

    then:
    def forbidden = thrown(IllegalStateException)
    forbidden.cause.message.contains('403')

    when:
    security.setAuthenticated(null, null)
    anonymous.get(created.id, [])

    then:
    thrown(IllegalStateException)

    cleanup:
    server?.close()
    org.apized.core.context.ApizedContext.destroy()
    org.apized.core.context.ApizedContext.provider = previousProvider
  }
}
