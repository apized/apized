package org.apized.micronaut

import io.micronaut.context.ApplicationContext
import org.apized.core.context.ApizedContext
import org.apized.core.context.ContextProvider
import org.apized.core.context.SecurityContext
import org.apized.core.context.RequestContext
import org.apized.core.error.exception.BadRequestException
import org.apized.core.search.SearchOperation
import org.apized.core.search.SearchTerm
import org.apized.micronaut.server.api.organization.BillingRepository
import org.apized.micronaut.server.api.organization.OrganizationRepository
import org.junit.Test

class CriteriaBindingTest {
  private static final UUID ORG_A = UUID.fromString('3fedcab7-97b7-4f81-b49f-2a70864f7cfa')
  private static final UUID ORG_B = UUID.fromString('d79d05fa-d670-44c2-91f1-866bd8798995')
  private static final UUID BILLING_A = UUID.fromString('5ea8fa88-8bb1-4bab-bc4a-d38f358fac9d')
  private static final UUID BILLING_B = UUID.fromString('55e9438c-8295-4d6e-b0a4-6b1d37aaf2a3')

  @Test
  void associationUuidSearch() {
    def previousProvider = ApizedContext.provider
    ApizedContext.provider = [get: { new ApizedContext(new RequestContext(), new SecurityContext(), null, null, null, null) }, destroy: {}] as ContextProvider
    def context = ApplicationContext.run('test')
    try {
      def repository = context.getBean(BillingRepository)
      def id = ORG_A
      def matches = repository.search([new SearchTerm('organization', SearchOperation.eq, id)], [], true).content
      assert matches*.id == [BILLING_A]
      def combined = repository.search([
        new SearchTerm('organization.id', SearchOperation.eq, id),
        new SearchTerm('organization', SearchOperation.eq, id)
      ], [], true).content
      assert combined*.id == matches*.id
      def nonMatches = repository.search([new SearchTerm('organization', SearchOperation.ne, id)], [], true).content
      assert nonMatches*.id == [BILLING_B]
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

  @Test
  void nestedAssociationSearch() {
    def previousProvider = ApizedContext.provider
    ApizedContext.provider = [get: { new ApizedContext(new RequestContext(), new SecurityContext(), null, null, null, null) }, destroy: {}] as ContextProvider
    def context = ApplicationContext.run('test')
    try {
      def billingRepository = context.getBean(BillingRepository)
      def organizationRepository = context.getBean(OrganizationRepository)

      // one hop keeps working
      assert billingRepository.search([new SearchTerm('organization.name', SearchOperation.eq, 'Org A')], [], true).content*.id == [BILLING_A]

      // two hops through two relationships reach the address of the billing
      assert organizationRepository.search([new SearchTerm('billing.address.city', SearchOperation.eq, 'City A')], [], true).content*.id == [ORG_A]
      assert organizationRepository.search([new SearchTerm('billing.address.city', SearchOperation.eq, 'City B')], [], true).content*.id == [ORG_B]
      assert organizationRepository.search([new SearchTerm('billing.address.city', SearchOperation.eq, 'City C')], [], true).content.empty

      // a path whose middle segment is a scalar can no longer be answered as the scalar alone
      def rejected = false
      try {
        organizationRepository.search([
          new SearchTerm('billing.companyName.doesNotExist', SearchOperation.eq, 'Oganization A LTD')
        ], [], true)
      } catch (BadRequestException e) {
        rejected = true
        assert e.message.contains('billing.companyName.doesNotExist')
        assert e.message.contains('companyName')
      }
      assert rejected

      // unknown relationships are still skipped instead of rejected
      assert organizationRepository.search([
        new SearchTerm('unknownRelation.name', SearchOperation.eq, 'Org A')
      ], [], true).content*.id as Set == [ORG_A, ORG_B] as Set
    } finally {
      context.close()
      ApizedContext.provider = previousProvider
    }
  }
}
