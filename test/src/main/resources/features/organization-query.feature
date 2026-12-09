@rest
Feature: Query organization lists

  Background:
    Given I login as admin

  Scenario: An empty organization list has no results
    When I list the organizations
    Then the response status is 200
    And the response path "content" contains 0 elements
    And the response contains
      | total | 0 |

  Scenario: Pagination returns the requested page and total
    Given I create an organization with
      | name | Alpha |
      | billing | [ companyName: 'Alpha LTD', vatNumber: 'PT123456789', address: [ line1: 'Street', city: 'City', country: 'PT', postalCode: '3000' ] ] |
    And the request succeeds
    And I create an organization with
      | name | Beta |
      | billing | [ companyName: 'Beta LTD', vatNumber: 'PT123456789', address: [ line1: 'Street', city: 'City', country: 'PT', postalCode: '3000' ] ] |
    And the request succeeds
    When I request the list at "/organizations" with query parameters
      | page | 2 |
      | pageSize | 1 |
      | sort | name> |
    Then the response status is 200
    And the response contains
      | page | 2 |
      | pageSize | 1 |
      | total | 2 |
      | totalPages | 2 |
    And the response path "content" contains 1 element
    And the response path "content.0" contains
      | name | Beta |

  Scenario: Search filters organizations by name
    Given I create an organization with
      | name | Alpha Company |
      | billing | [ companyName: 'Alpha LTD', vatNumber: 'PT123456789', address: [ line1: 'Street', city: 'City', country: 'PT', postalCode: '3000' ] ] |
    And the request succeeds
    And I create an organization with
      | name | Beta |
      | billing | [ companyName: 'Beta LTD', vatNumber: 'PT123456789', address: [ line1: 'Street', city: 'City', country: 'PT', postalCode: '3000' ] ] |
    And the request succeeds
    When I request the list at "/organizations" with query parameters
      | search | name=Alpha Company |
    Then the response status is 200
    And the response contains
      | total | 1 |
    And the response path "content" contains 1 element
    And the response path "content.0" contains
      | name | Alpha Company |

  Scenario: Sort orders organizations by name descending
    Given I create an organization with
      | name | Alpha |
      | billing | [ companyName: 'Alpha LTD', vatNumber: 'PT123456789', address: [ line1: 'Street', city: 'City', country: 'PT', postalCode: '3000' ] ] |
    And the request succeeds
    And I create an organization with
      | name | Beta |
      | billing | [ companyName: 'Beta LTD', vatNumber: 'PT123456789', address: [ line1: 'Street', city: 'City', country: 'PT', postalCode: '3000' ] ] |
    And the request succeeds
    When I request the list at "/organizations" with query parameters
      | sort | name< |
    Then the response status is 200
    And the response path "content" contains 2 elements
    And the response path "content.0" contains
      | name | Beta |
    And the response path "content.1" contains
      | name | Alpha |
