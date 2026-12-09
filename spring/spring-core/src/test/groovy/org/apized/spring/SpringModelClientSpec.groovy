package org.apized.spring

import com.fasterxml.jackson.databind.ObjectMapper
import com.sun.net.httpserver.HttpServer
import org.apized.core.ApizedConfig
import org.apized.core.FederationConfig
import org.apized.core.context.ApizedContext
import org.apized.core.security.model.User
import org.apized.spring.context.SpringContextProvider
import org.apized.spring.federation.SpringModelClient
import org.apized.spring.server.RemoteOrganization
import spock.lang.Specification

class SpringModelClientSpec extends Specification {
  def 'forwards the authenticated caller instead of configured credentials'() {
    given:
    def previousProvider = ApizedContext.provider
    ApizedContext.provider = new SpringContextProvider()
    ApizedContext.security.setAuthenticated(new User(id: UUID.randomUUID()), 'caller-token')
    def server = HttpServer.create(new InetSocketAddress('127.0.0.1', 0), 0)
    def requests = []
    server.createContext('/') { exchange ->
      requests << [method: exchange.requestMethod, uri: exchange.requestURI.toString(), auth: exchange.requestHeaders.getFirst('Authorization')]
      exchange.sendResponseHeaders(204, -1)
      exchange.close()
    }
    server.start()
    def config = new ApizedConfig(token: 'fallback', federation: [remote: new FederationConfig(headers: [Authorization: 'Bearer configured'], queryParams: ['version=2'])])
    def client = new SpringModelClient<RemoteOrganization>("http://127.0.0.1:${server.address.port}/items", RemoteOrganization, new ObjectMapper(), config, 'remote')
    def id = UUID.randomUUID()

    when:
    client.get(id, ['name'])

    then:
    requests == [[method: 'GET', uri: "/items/${id}?fields=name&version=2".toString(), auth: 'Bearer caller-token']]

    cleanup:
    server?.stop(0)
    ApizedContext.destroy()
    ApizedContext.provider = previousProvider
  }
}
