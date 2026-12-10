Feature: Multiple relationship mappings on one model

  Background:
    Given I login as admin

  Scenario: Two owning collections to the same type are stored separately
    Given I create a shapeTag as first with
      | name | Kitchen first |
    And the request succeeds
    And I create a shapeTag as second with
      | name | Kitchen second |
    And the request succeeds
    When I create a shapeKitchen as kitchen with
      | name         | One kitchen |
      | primaryTags  | ['${first.id}'] |
      | secondaryTags| ['${second.id}'] |
    Then the request succeeds
    And the responses are expanded to contain primaryTags
    And the responses are expanded to contain secondaryTags
    When I get a shapeKitchen with id ${kitchen.id}
    Then the response status is 200
    And the response path "primaryTags" contains 1 element
    And the response path "primaryTags" contains element with
      | id | ${first.id} |
      | name | Kitchen first |
    And the response path "secondaryTags" contains 1 element
    And the response path "secondaryTags" contains element with
      | id | ${second.id} |
      | name | Kitchen second |

  Scenario: The two collections can be swapped in one update
    Given I create a shapeTag as first with
      | name | Swap first |
    And the request succeeds
    And I create a shapeTag as second with
      | name | Swap second |
    And the request succeeds
    And I create a shapeKitchen as kitchen with
      | name          | Swap kitchen |
      | primaryTags   | ['${first.id}'] |
      | secondaryTags | ['${second.id}'] |
    And the request succeeds
    When I update a shapeKitchen with id ${kitchen.id} with
      | primaryTags   | ['${second.id}'] |
      | secondaryTags | ['${first.id}'] |
    Then the request succeeds
    And the responses are expanded to contain primaryTags
    And the responses are expanded to contain secondaryTags
    When I get a shapeKitchen with id ${kitchen.id}
    Then the response status is 200
    And the response path "primaryTags" contains 1 element
    And the response path "primaryTags" contains element with
      | id | ${second.id} |
    And the response path "secondaryTags" contains 1 element
    And the response path "secondaryTags" contains element with
      | id | ${first.id} |
