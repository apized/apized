package org.apized.micronaut

import org.apized.micronaut.server.api.organization.Organization
import org.apized.micronaut.server.api.organization.Organization$Proxy
import org.junit.Test

import java.time.LocalDateTime

class ProxyCopyTest {
  @Test
  void copiesInheritedReadOnlyJsonPropertiesFromPlainAndProxyModels() {
    def id = UUID.randomUUID()
    def user = UUID.randomUUID()
    def timestamp = LocalDateTime.now()
    def original = new Organization(id: id, name: 'test', createdBy: user, createdAt: timestamp, lastUpdatedBy: user, lastUpdatedAt: timestamp)
    def first = new Organization$Proxy(original)
    first.billing = null
    first.departments = []
    first.employees = []
    def second = new Organization$Proxy(first)
    [first, second].each {
      assert it.id == id
      assert it.name == 'test'
      assert it.createdBy == user
      assert it.createdAt == timestamp
      assert it.lastUpdatedBy == user
      assert it.lastUpdatedAt == timestamp
    }
  }
}
