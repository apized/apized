package org.apized.micronaut

import io.micronaut.context.ApplicationContext
import org.apized.core.context.ApizedContext
import org.apized.core.context.ContextProvider
import org.apized.core.context.SecurityContext
import org.apized.core.context.RequestContext
import org.apized.core.search.SearchOperation
import org.apized.core.search.SearchTerm
import org.apized.micronaut.server.api.organization.BillingRepository
import org.junit.Test

class CriteriaBindingTest {
  @Test
  void associationUuidSearch() {
    def previousProvider = ApizedContext.provider
    ApizedContext.provider = [get: { new ApizedContext(new RequestContext(), new SecurityContext(), null, null, null, null) }, destroy: {}] as ContextProvider
    def database = "jdbc:tc:postgresql:12:///criteria_${UUID.randomUUID().toString().replace('-', '')}"
    def context = ApplicationContext.run(['datasources.default.url': database], 'test')
    try {
      def repository = context.getBean(BillingRepository)
      def id = UUID.fromString('3fedcab7-97b7-4f81-b49f-2a70864f7cfa')
      def matches = repository.search([new SearchTerm('organization', SearchOperation.eq, id)], [], true).content
      assert matches*.id == [UUID.fromString('5ea8fa88-8bb1-4bab-bc4a-d38f358fac9d')]
      def combined = repository.search([
        new SearchTerm('organization.id', SearchOperation.eq, id),
        new SearchTerm('organization', SearchOperation.eq, id)
      ], [], true).content
      assert combined*.id == matches*.id
      def nonMatches = repository.search([new SearchTerm('organization', SearchOperation.ne, id)], [], true).content
      assert nonMatches*.id == [UUID.fromString('55e9438c-8295-4d6e-b0a4-6b1d37aaf2a3')]
      assert repository.search([new SearchTerm('organization', SearchOperation.eq, id.toString())], [], true).content*.id == matches*.id
      assert repository.search([new SearchTerm('organization', SearchOperation.ne, id.toString())], [], true).content*.id == nonMatches*.id
      assert repository.search([new SearchTerm('organization.name', SearchOperation.eq, 'Org A')], [], true).content*.id == matches*.id
      assert repository.search([new SearchTerm('organization', SearchOperation.eq, null)], [], true).content.empty
      assert repository.search([new SearchTerm('organization', SearchOperation.ne, null)], [], true).content.size() == 2
    } finally {
      context.close()
      ApizedContext.provider = previousProvider
    }
  }
}
