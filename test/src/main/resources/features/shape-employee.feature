Feature: Employee relationship shapes

  Background:
    Given I login as admin
    And I create an organization with
      | name | Shape org |
      | billing | [ companyName: 'Shape LTD', vatNumber: 'PT123', address: [ line1: 'Street', city: 'City', country: 'PT', postalCode: '3000' ] ] |
    And the request succeeds

  Scenario: Creating an employee with an inline address persists the address
    When I create an employee as employee with
      | name | Inline |
      | address | [ line1: 'First street', city: 'City', country: 'PT', postalCode: '3000' ] |
    Then the request succeeds
    And the responses are expanded to contain address
    When I get an employee with id ${employee.id}
    Then the response status is 200
    And the response path "address" contains
      | line1 | First street |
      | city | City |

  Scenario: A scalar update preserves the existing one-to-one address
    Given I create an employee as employee with
      | name | Before |
      | address | [ line1: 'First street', city: 'City', country: 'PT', postalCode: '3000' ] |
    And the request succeeds
    When I update an employee with id ${employee.id} with
      | name | After |
    Then the request succeeds
    And the responses are expanded to contain address
    When I get an employee with id ${employee.id}
    Then the response status is 200
    And the response contains
      | name | After |
    And the response path "address" contains
      | line1 | First street |

  Scenario: An employee can reference an existing department
    Given I create a department as department with
      | name | Engineering |
    And the request succeeds
    When I create an employee as employee with
      | name | Linked |
      | address | [ line1: 'Street', city: 'City', country: 'PT', postalCode: '3000' ] |
      | department | ${department.id} |
    Then the request succeeds
    And the responses are expanded to contain department
    When I get an employee with id ${employee.id}
    Then the response status is 200
    And the response path "department" contains
      | name | Engineering |

  Scenario: An employee can move between existing departments
    Given I create a department as first with
      | name | First |
    And the request succeeds
    And I create a department as second with
      | name | Second |
    And the request succeeds
    And I create an employee as employee with
      | name | Moving |
      | address | [ line1: 'Street', city: 'City', country: 'PT', postalCode: '3000' ] |
      | department | ${first.id} |
    And the request succeeds
    When I update an employee with id ${employee.id} with
      | department | ${second.id} |
    Then the request succeeds
    And the responses are expanded to contain department
    When I get an employee with id ${employee.id}
    Then the response status is 200
    And the response path "department" contains
      | name | Second |

  Scenario: A missing required address is rejected
    When I create an employee with
      | name | Missing address |
    Then the response status is 400
