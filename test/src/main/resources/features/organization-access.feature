Feature: Organization access boundaries

  Background:
    Given I login as admin
    And I create an organization as org with
      | name    | Original |
      | billing | [ companyName: 'Test LTD', vatNumber: 'PT123', address: [ line1: 'Street', city: 'City', country: 'PT', postalCode: '3000' ] ] |
    And the request succeeds

  Scenario: A request without credentials cannot retrieve an organization
    Given I make requests without credentials
    When I get an organization with id ${org.id}
    Then the response status is 403

  Scenario: A reader can retrieve an organization
    Given I login as reader
    When I get an organization with id ${org.id}
    Then the response status is 200
    And the response contains
      | name | Original |

  Scenario: A reader cannot update an organization
    Given I login as reader
    When I update an organization with id ${org.id} with
      | name | Changed |
    Then the response status is 403
    And the response path "errors" contains element with
      | message | (server.organization.update.${org.id}.name.Changed) Not allowed to update Organization with id ${org.id} with `name` set to Changed |
    Given I login as admin
    When I get an organization with id ${org.id}
    Then the response status is 200
    And the response contains
      | name | Original |

  Scenario: A reader cannot delete an organization
    Given I login as reader
    When I delete an organization with id ${org.id}
    Then the response status is 403
    Given I login as admin
    When I get an organization with id ${org.id}
    Then the response status is 200
    And the response contains
      | name | Original |

  Scenario: A reader cannot create an organization
    Given I login as reader
    When I create an organization with
      | name    | Forbidden |
      | billing | [ companyName: 'Test LTD', vatNumber: 'PT123', address: [ line1: 'Street', city: 'City', country: 'PT', postalCode: '3000' ] ] |
    Then the response status is 403
    Given I login as admin
    When I list the organizations
    Then the response status is 200
    And the response path "content" contains 1 element
    And the response path "content" contains element with
      | name | Original |

  Scenario: Retrieving a missing organization returns not found
    When I get an organization with id 00000000-0000-0000-0000-000000000001
    Then the response status is 404
    And the response path "errors" contains element with
      | message | Not Found |

  Scenario: An update persists without replacing untouched billing
    When I update an organization with id ${org.id} with
      | name | Updated |
    Then the request succeeds
    And the responses are expanded to contain billing
    When I get an organization with id ${org.id}
    Then the response status is 200
    And the response contains
      | name | Updated |
    And the response path "billing" contains
      | companyName | Test LTD |
      | vatNumber   | PT123 |

  Scenario: A blank name is rejected without changing the saved organization
    When I update an organization with id ${org.id} with
      | name |  |
    Then the response status is 400
    When I get an organization with id ${org.id}
    Then the response status is 200
    And the response contains
      | name | Original |

  Scenario: A reader can list organizations
    Given I login as reader
    When I list the organizations
    Then the response status is 200
    And the response path "content" contains 1 element
    And the response path "content" contains element with
      | name | Original |
