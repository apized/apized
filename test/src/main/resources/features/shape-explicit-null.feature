Feature: Explicit null relationship values

  Background:
    Given I login as admin

  Scenario: An explicit null detaches a many-to-one relationship
    Given I create an organization with
      | name    | Null org |
      | billing | [ companyName: 'Null LTD', vatNumber: 'PT123', address: [ line1: 'Street', city: 'City', country: 'PT', postalCode: '3000' ] ] |
    And the request succeeds
    And I create a department as department with
      | name | Nullable |
    And the request succeeds
    And I create an employee as employee with
      | name       | Detachable |
      | address    | [ line1: 'Street', city: 'City', country: 'PT', postalCode: '3000' ] |
      | department | ${department.id} |
    And the request succeeds
    When I list the employees with query parameters
      | search | department=${department.id} |
    Then the response status is 200
    And the response contains
      | total | 1 |
    When I update an employee with id ${employee.id} from employee-null-department.json
    Then the request succeeds
    When I list the employees with query parameters
      | search | department=${department.id} |
    Then the response status is 200
    And the response contains
      | total | 0 |
    When I get an employee with id ${employee.id}
    Then the response status is 200
    And the response contains
      | name | Detachable |

  # A null collection is not accepted as "clear the links"; the request is refused and
  # the stored links stay untouched.
  Scenario: An explicit null collection is rejected without changing links
    Given I create a shapeTag as tag with
      | name | Null tag |
    And the request succeeds
    And I create a shapeArticle as article with
      | name | Null tags article |
      | tags | ['${tag.id}'] |
    And the request succeeds
    When I update a shapeArticle with id ${article.id} from shape-article-null-tags.json
    Then the request fails
    And the responses are expanded to contain tags
    When I get a shapeArticle with id ${article.id}
    Then the response status is 200
    And the response path "tags" contains 1 element
    And the response path "tags" contains element with
      | id | ${tag.id} |
      | name | Null tag |
