Feature: JSON metadata persistence and permissions

  Scenario: Create, read and update nested metadata
    Given I login as admin
    When I create an organization as org with
      | name     | Metadata test |
      | metadata | [ nested: [ value: 'before' ], allowed: 'initial' ] |
      | billing  | [ companyName: 'Test LTD', vatNumber: 'PT123', address: [ line1: 'Street', city: 'City', country: 'PT', postalCode: '3000' ] ] |
    Then the request succeeds
    When I get an organization with id ${org.id}
    Then the request succeeds
    And the response path "metadata.nested" contains
      | value | before |
    When I update an organization with id ${org.id} with
      | metadata | [ nested: [ value: 'after' ], allowed: 'updated' ] |
    Then the request succeeds
    When I get an organization with id ${org.id}
    Then the request succeeds
    And the response path "metadata.nested" contains
      | value | after |
    And the response path "metadata" contains
      | allowed | updated |

  Scenario: A field-limited user can update the allowed metadata key
    Given I login as admin
    And I create an organization as org with
      | name     | Allowed metadata test |
      | metadata | [ allowed: 'initial', secret: 'unchanged' ] |
      | billing  | [ companyName: 'Test LTD', vatNumber: 'PT123', address: [ line1: 'Street', city: 'City', country: 'PT', postalCode: '3000' ] ] |
    Then the request succeeds
    Given I login as metadataEditor
    When I update an organization with id ${org.id} with
      | metadata | [ allowed: 'updated', secret: 'unchanged' ] |
    Then the request succeeds
    When I get an organization with id ${org.id}
    Then the request succeeds
    And the response path "metadata" contains
      | allowed | updated |
      | secret | unchanged |

  Scenario: Updating metadata alongside a relationship does not enable relationship deletion
    Given I login as admin
    And I create an organization with
      | name | Relationship snapshot test |
      | billing | [ companyName: 'Test LTD', vatNumber: 'PT123', address: [ line1: 'Street', city: 'City', country: 'PT', postalCode: '3000' ] ] |
    And I create a department as dep with
      | name | Snapshot department |
      | metadata | [ allowed: 'before' ] |
      | employees | [ [ name: 'Employee', address: [ line1: 'Street', city: 'City', country: 'PT', postalCode: '3000' ] ] ] |
    Then the request succeeds
    Given I login as metadataEditor
    When I update a department with id ${dep.id} with
      | metadata | [ allowed: 'after' ] |
      | employees | [] |
    Then the request succeeds
    Given I login as admin
    When I get an employee with id ${dep.employees[0]}
    Then the request succeeds
    And the response contains
      | name | Employee |

  Scenario: A field-limited user cannot change another metadata key
    Given I login as admin
    And I create an organization as org with
      | name     | Restricted metadata test |
      | metadata | [ allowed: 'initial', secret: 'unchanged' ] |
      | billing  | [ companyName: 'Test LTD', vatNumber: 'PT123', address: [ line1: 'Street', city: 'City', country: 'PT', postalCode: '3000' ] ] |
    Then the request succeeds
    Given I login as metadataEditor
    When I update an organization with id ${org.id} with
      | metadata | [ allowed: 'initial', secret: 'changed' ] |
    Then the request fails
    And the response path "errors" contains element with
      | message | (server.organization.update.${org.id}.metadata.secret.changed) Not allowed to update Organization with id ${org.id} with `metadata.secret` set to changed |
    When I update an organization with id ${org.id} with
      | metadata | [ allowed: 'initial' ] |
    Then the request fails
    And the response path "errors" contains element with
      | message | (server.organization.update.${org.id}.metadata.secret.null) Not allowed to update Organization with id ${org.id} with `metadata.secret` set to null |
    When I get an organization with id ${org.id}
    Then the request succeeds
    And the response path "metadata" contains
      | secret | unchanged |
