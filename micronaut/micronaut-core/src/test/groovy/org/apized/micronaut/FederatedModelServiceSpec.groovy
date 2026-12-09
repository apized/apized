package org.apized.micronaut

import org.apized.core.error.exception.NotFoundException
import org.apized.core.federation.AbstractFederatedModelService
import org.apized.core.federation.ModelClient
import org.apized.core.model.Action
import org.apized.core.model.Page
import org.apized.micronaut.server.api.employee.Employee
import spock.lang.Specification

class FederatedModelServiceSpec extends Specification {
  ModelClient<Employee> client = Mock()
  AbstractFederatedModelService<Employee> service = new TestFederatedService(client)

  private static class TestFederatedService extends AbstractFederatedModelService<Employee> {
    private final ModelClient<Employee> delegate

    TestFederatedService(ModelClient<Employee> delegate) { this.delegate = delegate }

    @Override
    protected ModelClient<Employee> getClient() { delegate }

    @Override
    Class<Employee> getType() { Employee }
  }

  def "paginated list overloads delegate without altering arguments"() {
    given:
    def search = []
    def sort = []
    def result = Page.builder().content([]).build()

    when:
    def actual = explicitFlag ? service.list(2, 15, search, sort, false) : service.list(2, 15, search, sort)

    then:
    1 * client.list(2, 15, search, sort) >> result
    actual.is(result)

    where:
    explicitFlag << [false, true]
  }

  def "skip automatic filters and unbounded lists are rejected without remote calls"() {
    when:
    if (unbounded) {
      service.list([], [], false)
    } else {
      service.list(1, 10, [], [], true)
    }

    then:
    thrown(UnsupportedOperationException)
    0 * client._

    where:
    unbounded << [false, true]
  }

  def "update delegates the supplied id even when model has a different id"() {
    given:
    def id = UUID.randomUUID()
    def model = new Employee(id: UUID.randomUUID())
    def result = new Employee()

    when:
    def actual = service.update(id, model)

    then:
    1 * client.update(id, model) >> result
    actual.is(result)
  }

  def "missing remote model is not found"() {
    given:
    def id = UUID.randomUUID()

    when:
    service.get(id)

    then:
    1 * client.get(id) >> null
    thrown(NotFoundException)
  }

  def "interruption is propagated with interrupt status restored"() {
    given:
    def id = UUID.randomUUID()
    def interruption = new InterruptedException('interrupted')

    when:
    service.get(id)

    then:
    1 * client.get(id) >> { throw interruption }
    def failure = thrown(IllegalStateException)
    failure.cause.is(interruption)
    Thread.currentThread().isInterrupted()

    cleanup:
    Thread.interrupted()
  }

  def "local execution plans are unsupported"() {
    when:
    service.planExecutions(null, Action.GET, new Employee(), true)

    then:
    thrown(UnsupportedOperationException)
    0 * client._
  }
}
