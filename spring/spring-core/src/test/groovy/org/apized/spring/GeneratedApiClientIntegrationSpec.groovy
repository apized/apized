package org.apized.spring

import tools.jackson.databind.ObjectMapper
import org.apized.core.ApizedConfig
import org.apized.spring.federation.SpringModelClient
import org.apized.core.context.ApizedContext
import org.apized.core.security.model.User
import org.apized.spring.server.Application
import org.apized.spring.server.RemoteOrganization
import org.apized.spring.server.RemoteOrganizationService
import org.apized.spring.server.api.address.Address
import org.apized.spring.server.api.organization.Billing
import org.apized.test.integration.mocks.AbstractUserResolverMock
import org.springframework.boot.SpringApplication
import org.springframework.boot.web.server.context.WebServerApplicationContext
import spock.lang.Specification

class GeneratedApiClientIntegrationSpec extends Specification {
  def 'generated federated bean creates and reads persisted data and respects caller identity'() {
    given:
    def previousProvider = ApizedContext.provider
    def socket = new ServerSocket(0)
    def port = socket.localPort
    socket.close()
    def application = new SpringApplication(Application)
    application.setAdditionalProfiles('test')
    def server = (WebServerApplicationContext) application.run("--server.port=${port}", "--apized.federation.remote-test.base-url=http://localhost:${port}")
    def resolver = server.getBean(AbstractUserResolverMock)
    def admin = new User(id: UUID.randomUUID(), permissions: ['*'])
    def other = new User(id: UUID.randomUUID(), permissions: [])
    resolver.users[admin.id] = admin
    resolver.users[other.id] = other
    def security = ApizedContext.getSecurity()
    security.setAuthenticated(admin, admin.id.toString())
    def generated = server.getBean(RemoteOrganizationService)
    assert server.getBean(org.apized.spring.server.RemoteOrganizationDeserializer) != null
    def mapper = server.getBean(ObjectMapper)
    def expectedId = UUID.randomUUID()
    def explicitMapper = tools.jackson.databind.json.JsonMapper.builder().addModule(server.getBean('apizedModelModule', tools.jackson.databind.module.SimpleModule)).build()
    try (def ignored = org.apized.spring.federation.RemoteResponseContext.open()) {
      assert explicitMapper.readValue('{"id":"' + expectedId + '"}', RemoteOrganization).id == expectedId
      assert mapper.readValue('{"id":"' + expectedId + '"}', RemoteOrganization).id == expectedId
    }
    def expandedClient = new SpringModelClient<RemoteOrganization>("http://localhost:${port}/organizations", RemoteOrganization, server.getBean(ObjectMapper), server.getBean(ApizedConfig), 'remote-test')
    def model = new RemoteOrganization(name: 'Generated client organization', billing: new Billing(companyName: 'Example Ltd', vatNumber: 'PT123456789', address: new Address(line1: 'Street', city: 'City', postalCode: '3000', country: 'PT')))

    when:
    def created = generated.create(model)
    def fetched = generated.get(created.id)

    then:
    created.id != null
    fetched.id == created.id
    fetched.name == 'Generated client organization'

    when:
    def billingUpdate = new Billing(id: fetched.billing.id, companyName: 'Updated Ltd')
    billingUpdate._getModelMetadata().touched.add('companyName')
    def nestedUpdate = new RemoteOrganization(billing: billingUpdate)
    nestedUpdate._getModelMetadata().touched.add('billing')
    generated.update(created.id, nestedUpdate)
    def afterNestedUpdate = expandedClient.get(created.id, ['*', 'billing.*', 'billing.address.*'])

    then:
    afterNestedUpdate.name == 'Generated client organization'
    afterNestedUpdate.billing.id == fetched.billing.id
    afterNestedUpdate.billing.companyName == 'Updated Ltd'
    afterNestedUpdate.billing.vatNumber == 'PT123456789'
    afterNestedUpdate.billing.address.line1 == 'Street'
    afterNestedUpdate.billing.address.city == 'City'

    when:
    security.setAuthenticated(other, other.id.toString())
    def forbiddenModel = new RemoteOrganization(name: 'Forbidden change', billing: model.billing)
    forbiddenModel._getModelMetadata().touched.add('name')
    generated.update(created.id, forbiddenModel)

    then:
    def forbidden = thrown(IllegalStateException)
    forbidden.cause.message.contains('403')

    when:
    security.setAuthenticated(admin, admin.id.toString())

    then:
    generated.get(created.id).name == 'Generated client organization'

    when:
    security.setAuthenticated(other, other.id.toString())
    generated.get(created.id)

    then:
    def denied = thrown(IllegalStateException)
    denied.cause.message.contains('403')

    when:
    security.setAuthenticated(null, null)
    generated.get(created.id)

    then:
    thrown(IllegalStateException)

    cleanup:
    server?.close()
    ApizedContext.destroy()
    ApizedContext.provider = previousProvider
  }
}
