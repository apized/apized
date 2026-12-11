@rest
Feature: Query organizations through nested relationships

  Background:
    Given I login as admin
    And I create an organization with
      | name    | Alpha Company |
      | billing | [ companyName: 'Alpha LTD', vatNumber: 'PT123456789', address: [ line1: 'Street 1', city: 'City A', country: 'PT', postalCode: '3000' ] ] |
    And the request succeeds
    And I create an organization with
      | name    | Beta Company |
      | billing | [ companyName: 'Beta LTD', vatNumber: 'PT123456789', address: [ line1: 'Street 2', city: 'City B', country: 'PT', postalCode: '3000' ] ] |
    And the request succeeds

  Scenario: Search reaches a field two relationships away
    When I list the organizations with query parameters
      | search | billing.address.city=City A |
    Then the response status is 200
    And the response contains
      | total | 1 |
    And the response path "content" contains 1 element
    And the response path "content.0" contains
      | name | Alpha Company |

  Scenario: Search through a single relationship keeps working
    When I list the organizations with query parameters
      | search | billing.companyName=Beta LTD |
    Then the response status is 200
    And the response contains
      | total | 1 |
    And the response path "content.0" contains
      | name | Beta Company |

  Scenario: A scalar in the middle of a search path is rejected
    When I list the organizations with query parameters
      | search | billing.companyName.doesNotExist=Alpha LTD |
    Then the response status is 400

  Scenario: An unknown relationship still skips the search term
    When I list the organizations with query parameters
      | search | unknownRelation.name=Alpha Company |
    Then the response status is 200
    And the response contains
      | total | 2 |
