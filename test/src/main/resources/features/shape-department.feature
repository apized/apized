Feature: Department relationship shapes

  Background:
    Given I login as admin
    And I create an organization with
      | name    | Org 1 |
      | billing | [ companyName: 'Org 2 LTD', vatNumber: 'PT123456789', address: [ line1: 'Street', city: 'City', country: 'PT', postalCode: '3000' ] ] |
    Then the request succeeds

  Scenario: A department tree retains multiple branches on read
    Given I create a department as root with
      | name     | Root |
      | children | [ [ name: 'North', children: [ [ name: 'North Team' ] ] ], [ name: 'South' ] ] |
    And the request succeeds
    And the responses are expanded to contain children
    And the responses are expanded to contain children.children
    When I get a department with id ${root.id}
    Then the response status is 200
    And the response contains
      | name | Root |
    And the response path "children" contains 2 elements
    And the response path "children" contains element with
      | name | North |
    And the response path "children" contains element with
      | name | South |

  Scenario: A partial department update preserves its employees
    Given I create a department as dep with
      | name      | Original |
      | employees | [ [ name: 'Alice', address: [ line1: 'Street', city: 'City', country: 'PT', postalCode: '3000' ] ], [ name: 'Bob', address: [ line1: 'Street', city: 'City', country: 'PT', postalCode: '3000' ] ] ] |
    And the request succeeds
    When I update a department with id ${dep.id} with
      | name | Renamed |
    Then the request succeeds
    And the responses are expanded to contain employees
    When I get a department with id ${dep.id}
    Then the response status is 200
    And the response contains
      | name | Renamed |
    And the response path "employees" contains 2 elements
    And the response path "employees" contains element with
      | name | Alice |
    And the response path "employees" contains element with
      | name | Bob |

  Scenario: Removing one employee preserves the other relationship
    Given I create a department as dep with
      | name      | Department |
      | employees | [ [ name: 'Alice', address: [ line1: 'Street', city: 'City', country: 'PT', postalCode: '3000' ] ], [ name: 'Bob', address: [ line1: 'Street', city: 'City', country: 'PT', postalCode: '3000' ] ] ] |
    And the request succeeds
    When I update a department with id ${dep.id} with
      | employees | ['${dep.employees[0]}'] |
    Then the request succeeds
    And the responses are expanded to contain employees
    When I get a department with id ${dep.id}
    Then the response status is 200
    And the response path "employees" contains 1 element
    And the response path "employees" contains element with
      | name | Alice |
