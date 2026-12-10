package org.apized.spring

import org.apized.core.behaviour.BehaviourManager
import org.apized.core.context.ApizedContext
import org.apized.core.context.ContextProvider
import org.apized.core.context.SecurityContext
import org.apized.core.error.exception.ForbiddenException
import org.apized.core.execution.Execution
import org.apized.core.model.Action
import org.apized.core.model.When
import org.apized.core.security.CheckPermissionBehaviour
import org.apized.core.security.enricher.PermissionEnricherManager
import org.apized.core.security.model.User
import org.apized.spring.core.SpringApizedConfig
import org.apized.spring.server.api.organization.Organization
import org.junit.After
import org.junit.Before
import org.junit.Test

import static org.junit.Assert.*

class JsonPermissionTest {
  ContextProvider previousProvider
  CheckPermissionBehaviour behaviour
  Organization organization

  @Before
  void setup() {
    previousProvider = ApizedContext.provider
    def security = new SecurityContext(user: new User(permissions: ['server.organization.update.*.metadata.allowed']))
    def context = new ApizedContext(null, security, null, null, null, null)
    ApizedContext.provider = [get: { context }, destroy: {}] as ContextProvider
    def config = new SpringApizedConfig(slug: 'server')
    behaviour = new CheckPermissionBehaviour(config, new BehaviourManager(), new PermissionEnricherManager())
    organization = new Organization(id: UUID.randomUUID())
    organization._getModelMetadata().touched.add('metadata')
  }

  @After
  void cleanup() {
    ApizedContext.provider = previousProvider
  }

  @Test
  void missingOriginalRejectsEmptyAndReplacementMaps() {
    [[:], [allowed: 'new']].each { replacement ->
      organization.metadata = replacement
      try {
        checkUpdate()
        fail('Expected missing original to be forbidden')
      } catch (ForbiddenException expected) {
        assertNotNull(expected)
      }
    }
  }

  @Test
  void knownNullSnapshotPermitsAuthorizedKey() {
    organization.metadata = [allowed: 'new']
    organization._getModelMetadata().originalJsonValues.put('metadata', null)
    checkUpdate()
  }

  @Test
  void fieldWidePermissionPermitsUpdateWithoutOriginal() {
    ApizedContext.security.user.permissions = ['server.organization.update.*.metadata']
    organization.metadata = [:]
    checkUpdate()
  }

  private void checkUpdate() {
    behaviour.process(Organization, When.BEFORE, Action.UPDATE,
      Execution.builder().id(organization.id).input(organization).build())
  }
}
