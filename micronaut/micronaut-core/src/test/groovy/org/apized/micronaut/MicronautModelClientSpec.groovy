package org.apized.micronaut

import com.sun.net.httpserver.HttpServer
import io.micronaut.context.ApplicationContext
import io.micronaut.serde.ObjectMapper
import org.apized.core.ApizedConfig
import org.apized.core.FederationConfig
import org.apized.core.search.SearchOperation
import org.apized.core.search.SearchTerm
import org.apized.micronaut.federation.MicronautModelClient
import org.apized.micronaut.server.api.employee.Employee
import spock.lang.Specification

class MicronautModelClientSpec extends Specification {
  def "real application mapper roundtrips CRUD and a typed page over HTTP"() {
    given:
    def previousProvider = org.apized.core.context.ApizedContext.provider
    org.apized.core.context.ApizedContext.provider = new org.apized.micronaut.context.MicronautContextProvider()
    org.apized.core.context.ApizedContext.getSecurity().setAuthenticated(new org.apized.core.security.model.User(id: UUID.randomUUID()), 'caller-token')
    def context = ApplicationContext.run(['datasources.default.enabled': false, 'flyway.datasources.default.enabled': false])
    def mapper = context.getBean(ObjectMapper)
    def server = HttpServer.create(new InetSocketAddress('127.0.0.1', 0), 0)
    def requests = []
    def id = UUID.randomUUID()
    server.createContext('/') { exchange ->
      def body = exchange.requestBody.text
      requests << [method: exchange.requestMethod, path: exchange.requestURI.path, body: body]
      def response = exchange.requestURI.query?.contains('page=') ?
        """{"content":[{"id":"${id}","name":"listed"}],"page":1,"pageSize":10,"totalPages":1,"total":1}""" :
        """{"id":"${id}","name":"${exchange.requestMethod.toLowerCase()}","createdBy":"${id}"}"""
      def bytes = response.getBytes('UTF-8')
      exchange.responseHeaders.add('Content-Type', 'application/json')
      exchange.sendResponseHeaders(200, bytes.length)
      exchange.responseBody.write(bytes)
      exchange.close()
    }
    server.start()
    def client = new MicronautModelClient<RoundtripModel>("http://127.0.0.1:${server.address.port}/items", RoundtripModel, mapper, new ApizedConfig(), null)
    def model = new RoundtripModel(id: id, name: 'submitted')
    model._getModelMetadata().touched.add('name')

    when:
    def created = client.create(model, [])
    def fetched = client.get(id, [])
    def updated = client.update(id, model, [])
    def page = client.list(1, 10, [], [], [])
    def deleted = client.delete(id, [])

    then:
    [created.name, fetched.name, updated.name, deleted.name] == ['post', 'get', 'put', 'delete']
    [created.id, fetched.id, updated.id, deleted.id] == [id, id, id, id]
    fetched.createdBy == id
    mapper.readValue('{"createdBy":"' + id + '"}', RoundtripModel).createdBy == null
    !org.apized.micronaut.federation.RemoteResponseContext.isActive()
    page.content.size() == 1
    page.content[0] instanceof RoundtripModel
    page.content[0].id == id
    page.content[0].name == 'listed'
    [page.page, page.pageSize, page.totalPages, page.total] == [1, 10, 1, 1L]
    requests*.method == ['POST', 'GET', 'PUT', 'GET', 'DELETE']
    requests*.path == ['/items', "/items/${id}".toString(), "/items/${id}".toString(), '/items', "/items/${id}".toString()]
    new groovy.json.JsonSlurper().parseText(requests[0].body).name == 'submitted'
    new groovy.json.JsonSlurper().parseText(requests[2].body).name == 'submitted'

    cleanup:
    server?.stop(0)
    context?.close()
    org.apized.core.context.ApizedContext.destroy()
    org.apized.core.context.ApizedContext.provider = previousProvider
  }
  def "remote nested models and collections decode without lookup and malformed responses clean up context"() {
    given:
    def previousProvider = org.apized.core.context.ApizedContext.provider
    org.apized.core.context.ApizedContext.provider = new org.apized.micronaut.context.MicronautContextProvider()
    org.apized.core.context.ApizedContext.getSecurity().setAuthenticated(new org.apized.core.security.model.User(id: UUID.randomUUID()), 'caller-token')
    def context = ApplicationContext.run(['datasources.default.enabled': false, 'flyway.datasources.default.enabled': false])
    def mapper = context.getBean(ObjectMapper)
    def server = HttpServer.create(new InetSocketAddress('127.0.0.1', 0), 0)
    def id = UUID.randomUUID()
    def childId = UUID.randomUUID()
    def malformed = false
    server.createContext('/') { exchange ->
      def response = malformed ? '{"child":{' : """{"id":"${id}","child":{"id":"${childId}","name":"nested","createdBy":"${id}"},"children":[{"id":"${childId}","name":"member","createdBy":"${id}"}]}"""
      def bytes = response.getBytes('UTF-8')
      exchange.sendResponseHeaders(200, bytes.length)
      exchange.responseBody.write(bytes)
      exchange.close()
    }
    server.start()
    def client = new MicronautModelClient<RoundtripModel>("http://127.0.0.1:${server.address.port}/items", RoundtripModel, mapper, new ApizedConfig(), null)

    when:
    def result = client.get(id, [])

    then:
    result.child.id == childId
    result.child.name == 'nested'
    result.child.createdBy == id
    result.children*.name == ['member']
    result.children[0].id == childId
    result.children[0].createdBy == id
    !org.apized.micronaut.federation.RemoteResponseContext.isActive()

    when:
    malformed = true
    client.get(id, [])

    then:
    thrown(Exception)
    !org.apized.micronaut.federation.RemoteResponseContext.isActive()
    mapper.readValue('{"createdBy":"' + id + '"}', RoundtripModel).createdBy == null

    cleanup:
    server?.stop(0)
    context?.close()
    org.apized.core.context.ApizedContext.destroy()
    org.apized.core.context.ApizedContext.provider = previousProvider
  }

  def "remote scalar model references decode as id-only objects without lookup"() {
    given:
    def previousProvider = org.apized.core.context.ApizedContext.provider
    org.apized.core.context.ApizedContext.provider = new org.apized.micronaut.context.MicronautContextProvider()
    org.apized.core.context.ApizedContext.getSecurity().setAuthenticated(new org.apized.core.security.model.User(id: UUID.randomUUID()), 'caller-token')
    def context = ApplicationContext.run(['datasources.default.enabled': false, 'flyway.datasources.default.enabled': false])
    def server = HttpServer.create(new InetSocketAddress('127.0.0.1', 0), 0)
    def id = UUID.randomUUID()
    def childId = UUID.randomUUID()
    server.createContext('/') { exchange ->
      def bytes = """{"id":"${id}","child":"${childId}","children":["${childId}"]}""".getBytes('UTF-8')
      exchange.sendResponseHeaders(200, bytes.length)
      exchange.responseBody.write(bytes)
      exchange.close()
    }
    server.start()
    def client = new MicronautModelClient<RoundtripModel>("http://127.0.0.1:${server.address.port}/items", RoundtripModel, context.getBean(ObjectMapper), new ApizedConfig(), null)

    when:
    def result = client.get(id, [])

    then:
    result.child.id == childId
    result.children*.id == [childId]
    !org.apized.micronaut.federation.RemoteResponseContext.isActive()

    cleanup:
    server?.stop(0)
    context?.close()
    org.apized.core.context.ApizedContext.destroy()
    org.apized.core.context.ApizedContext.provider = previousProvider
  }

  def "outgoing mutation bodies do not inherit caller response projection"() {
    given:
    def previousProvider = org.apized.core.context.ApizedContext.provider
    org.apized.core.context.ApizedContext.provider = new org.apized.micronaut.context.MicronautContextProvider()
    org.apized.core.context.ApizedContext.getSecurity().setAuthenticated(new org.apized.core.security.model.User(id: UUID.randomUUID()), 'caller-token')
    def context = ApplicationContext.run(['datasources.default.enabled': false, 'flyway.datasources.default.enabled': false])
    def mapper = context.getBean(ObjectMapper)
    def server = HttpServer.create(new InetSocketAddress('127.0.0.1', 0), 0)
    def bodies = []
    server.createContext('/') { exchange ->
      bodies << new groovy.json.JsonSlurper().parseText(exchange.requestBody.text)
      exchange.sendResponseHeaders(204, -1)
      exchange.close()
    }
    server.start()
    def client = new MicronautModelClient<RoundtripModel>("http://127.0.0.1:${server.address.port}/items", RoundtripModel, mapper, new ApizedConfig(), null)
    def id = UUID.randomUUID()
    def model = new RoundtripModel(id: id, name: 'submitted')
    model._getModelMetadata().touched.add('name')
    org.apized.core.context.ApizedContext.getRequest().getFields().put('createdAt', [:])

    when:
    client.create(model, [])
    client.update(id, model, [])

    then:
    bodies*.name == ['submitted', 'submitted']

    cleanup:
    server?.stop(0)
    context?.close()
    org.apized.core.context.ApizedContext.destroy()
    org.apized.core.context.ApizedContext.provider = previousProvider
  }

  def "update uses caller identity over configured credentials and preserves query parameters"() {
    given:
    def previousProvider = org.apized.core.context.ApizedContext.provider
    org.apized.core.context.ApizedContext.provider = new org.apized.micronaut.context.MicronautContextProvider()
    org.apized.core.context.ApizedContext.getSecurity().setAuthenticated(new org.apized.core.security.model.User(id: UUID.randomUUID()), 'caller-token')
    def server = HttpServer.create(new InetSocketAddress('127.0.0.1', 0), 0)
    def requests = []
    server.createContext('/') { exchange ->
      requests << [method: exchange.requestMethod, uri: exchange.requestURI.toString(), auth: exchange.requestHeaders.getFirst('Authorization'), body: exchange.requestBody.text]
      exchange.sendResponseHeaders(204, -1)
      exchange.close()
    }
    server.start()
    def federation = new FederationConfig(headers: [authorization: 'Bearer configured'], queryParams: ['version=2'])
    def config = new ApizedConfig(token: 'fallback', federation: [remote: federation])
    def mapper = Mock(ObjectMapper)
    def client = new MicronautModelClient<Employee>("http://127.0.0.1:${server.address.port}/items?existing=1", Employee, mapper, config, 'remote')
    def id = UUID.randomUUID()
    def model = new Employee()
    model._getModelMetadata().touched.add('name')

    when:
    def result = client.update(id, model, ['name'])

    then:
    1 * mapper.writeValueAsString(model) >> '{"name":"updated"}'
    result == null
    requests == [[method: 'PUT', uri: "/items/${id}?existing=1&fields=name&version=2".toString(), auth: 'Bearer caller-token', body: '{"name":"updated"}']]

    cleanup:
    server?.stop(0)
    org.apized.core.context.ApizedContext.destroy()
    org.apized.core.context.ApizedContext.provider = previousProvider
  }

  def "invalid ids and remote not found are handled explicitly"() {
    given:
    def previousProvider = org.apized.core.context.ApizedContext.provider
    org.apized.core.context.ApizedContext.provider = new org.apized.micronaut.context.MicronautContextProvider()
    org.apized.core.context.ApizedContext.getSecurity().setAuthenticated(new org.apized.core.security.model.User(id: UUID.randomUUID()), 'caller-token')
    def server = HttpServer.create(new InetSocketAddress('127.0.0.1', 0), 0)
    server.createContext('/') { exchange ->
      exchange.sendResponseHeaders(404, -1)
      exchange.close()
    }
    server.start()
    def client = new MicronautModelClient<Employee>("http://127.0.0.1:${server.address.port}/items", Employee, Mock(ObjectMapper), new ApizedConfig(), null)

    when:
    client.get(UUID.randomUUID(), [])

    then:
    thrown(org.apized.core.error.exception.NotFoundException)

    when:
    client.update(UUID.randomUUID(), new Employee(id: UUID.randomUUID()), [])

    then:
    thrown(IllegalArgumentException)

    when:
    client.get(null, [])

    then:
    thrown(NullPointerException)

    cleanup:
    server?.stop(0)
    org.apized.core.context.ApizedContext.destroy()
    org.apized.core.context.ApizedContext.provider = previousProvider
  }

  def "missing or malformed caller token fails before any HTTP request"() {
    given:
    def previousProvider = org.apized.core.context.ApizedContext.provider
    org.apized.core.context.ApizedContext.provider = new org.apized.micronaut.context.MicronautContextProvider()
    org.apized.core.context.ApizedContext.getSecurity().setAuthenticated(new org.apized.core.security.model.User(id: UUID.randomUUID()), token)
    def server = HttpServer.create(new InetSocketAddress('127.0.0.1', 0), 0)
    def requests = new java.util.concurrent.atomic.AtomicInteger()
    server.createContext('/') { exchange ->
      requests.incrementAndGet()
      exchange.sendResponseHeaders(204, -1)
      exchange.close()
    }
    server.start()
    def federation = new FederationConfig(headers: [Authorization: 'Bearer configured'])
    def config = new ApizedConfig(token: 'fallback', federation: [remote: federation])
    def client = new MicronautModelClient<Employee>("http://127.0.0.1:${server.address.port}/items", Employee, Mock(ObjectMapper), config, 'remote')

    when:
    client.get(UUID.randomUUID(), [])

    then:
    thrown(IllegalStateException)
    requests.get() == 0

    cleanup:
    server?.stop(0)
    org.apized.core.context.ApizedContext.destroy()
    org.apized.core.context.ApizedContext.provider = previousProvider

    where:
    token << [null, '', '   ', 'caller token', 'caller\ttoken', 'caller\ntoken']
  }

  def "changed effective user cannot forward another user's token"() {
    given:
    def previousProvider = org.apized.core.context.ApizedContext.provider
    org.apized.core.context.ApizedContext.provider = new org.apized.micronaut.context.MicronautContextProvider()
    def security = org.apized.core.context.ApizedContext.getSecurity()
    security.setAuthenticated(new org.apized.core.security.model.User(id: UUID.randomUUID()), 'caller-token')
    security.setUser(new org.apized.core.security.model.User(id: UUID.randomUUID()))
    def server = HttpServer.create(new InetSocketAddress('127.0.0.1', 0), 0)
    def requests = new java.util.concurrent.atomic.AtomicInteger()
    server.createContext('/') { exchange ->
      requests.incrementAndGet()
      exchange.sendResponseHeaders(204, -1)
      exchange.close()
    }
    server.start()
    def client = new MicronautModelClient<Employee>("http://127.0.0.1:${server.address.port}/items", Employee, Mock(ObjectMapper), new ApizedConfig(token: 'fallback'), null)

    when:
    client.get(UUID.randomUUID(), [])

    then:
    thrown(IllegalStateException)
    requests.get() == 0

    cleanup:
    server?.stop(0)
    org.apized.core.context.ApizedContext.destroy()
    org.apized.core.context.ApizedContext.provider = previousProvider
  }

  def "rejects ambiguous search before HTTP request"() {
    given:
    def client = new MicronautModelClient<Employee>('http://127.0.0.1:1/items', Employee, Mock(ObjectMapper), new ApizedConfig(), null)
    def search = [new SearchTerm('name', SearchOperation.eq, 'a>=b')]

    when:
    client.list(1, 10, search, [], [])

    then:
    thrown(IllegalArgumentException)
  }
}
