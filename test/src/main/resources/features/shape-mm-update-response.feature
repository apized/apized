Feature: Many-to-many updates in the update response

  Background:
    Given I login as admin
    And I create a shapeTag as first with
      | name | First tag |
    And the request succeeds

  Scenario: Adding an existing target is visible in the update response
    Given I create a shapeArticle as article with
      | name | Adding |
      | tags | ['${first.id}'] |
    And the request succeeds
    And I create a shapeTag as second with
      | name | Second tag |
    And the request succeeds
    When I update a shapeArticle with id ${article.id} with
      | tags | ['${first.id}', '${second.id}'] |
    Then the request succeeds
    And the response path "tags" contains 2 elements

  Scenario: An expanded update response is compared against target ids
    Given I create a shapeArticle as article with
      | name | Expanded |
      | tags | ['${first.id}'] |
    And the request succeeds
    And the responses are expanded to contain tags
    When I update a shapeArticle with id ${article.id} with
      | tags | ['${first.id}'] |
    Then the request succeeds
    And the response contains
      | tags | [ '${first.id}' ] |

  Scenario: Removing a target is visible in the update response
    Given I create a shapeArticle as article with
      | name | Removing |
      | tags | ['${first.id}'] |
    And the request succeeds
    When I update a shapeArticle with id ${article.id} with
      | tags | [] |
    Then the request succeeds
    And the response path "tags" contains 0 elements
