package org.apized.micronaut

import org.apized.core.ModelMapper
import org.apized.core.audit.annotation.AuditField
import org.apized.core.audit.annotation.AuditIgnore
import org.apized.micronaut.server.api.organization.Organization
import org.junit.Test

class ModelMapperTest {
  @Test
  void excludesWriteOnlyPropertiesFromSnapshots() {
    def organization = new Organization(name: 'Acme', password: 'secret')

    def snapshot = new ModelMapper(AuditField, AuditIgnore).createMapOf(organization)

    assert snapshot.name == 'Acme'
    assert !snapshot.containsKey('password')
  }
}
