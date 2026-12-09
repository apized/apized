Feature: Mixed relationship updates

  Background:
    Given I login as admin

  Scenario: Retain, remove and create targets in one update
    Given I create a shapeTag as retained with
      | name | Retained |
    And the request succeeds
    And I create a shapeTag as removed with
      | name | Removed |
    And the request succeeds
    And I create a shapeArticle as article with
      | name | Original |
      | tags | ['${retained.id}', '${removed.id}'] |
    And the request succeeds
    When I update a shapeArticle with id ${article.id} with
      | name | Updated |
      | tags | ['${retained.id}', [name: 'Created']] |
    Then the request succeeds
    And the responses are expanded to contain tags
    When I get a shapeArticle with id ${article.id}
    Then the response status is 200
    And the response contains
      | name | Updated |
    And the response path "tags" contains 2 elements
    And the response path "tags" contains element with
      | name | Retained |
    And the response path "tags" contains element with
      | name | Created |
    When I get a shapeTag with id ${removed.id}
    Then the response status is 200
    And the response contains
      | name | Removed |

  Scenario: A late cascade failure rolls back a mixed update
    Given I create a shapeCascadeTarget as retained with
      | name | Retained |
    And the request succeeds
    And I create a shapeCascadeTarget as shared with
      | name | Shared |
    And the request succeeds
    And I create a shapeCascadeRemove as first with
      | name | Original |
      | targets | ['${retained.id}', '${shared.id}'] |
    And the request succeeds
    And I create a shapeCascadeRemove as second with
      | name | Other |
      | targets | ['${shared.id}'] |
    And the request succeeds
    When I update a shapeCascadeRemove with id ${first.id} with
      | name | Must roll back |
      | targets | ['${retained.id}', [name: 'Must not persist']] |
    Then the request fails
    And the responses are expanded to contain targets
    When I get a shapeCascadeRemove with id ${first.id}
    Then the response status is 200
    And the response contains
      | name | Original |
    And the response path "targets" contains 2 elements
    And the response path "targets" contains element with
      | name | Retained |
    And the response path "targets" contains element with
      | name | Shared |
    When I get a shapeCascadeRemove with id ${second.id}
    Then the response status is 200
    And the response path "targets" contains 1 element
    And the response path "targets" contains element with
      | name | Shared |
    When I list the shapeCascadeTargets
    Then the response status is 200
    And the response contains
      | total | 2 |
