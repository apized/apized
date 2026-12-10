Feature: Cyclic relationship graphs

  Background:
    Given I login as admin

  Scenario: Mutually referencing records can be linked
    Given I create a shapeCircle as first with
      | name | Cycle first |
    And the request succeeds
    And I create a shapeCircle as second with
      | name | Cycle second |
    And the request succeeds
    When I update a shapeCircle with id ${first.id} with
      | name  | Cycle first |
      | peers | ['${second.id}'] |
    Then the request succeeds
    And the responses are expanded to contain peers
    When I get a shapeCircle with id ${first.id}
    Then the response status is 200
    And the response path "peers" contains 1 element
    And the response path "peers" contains element with
      | id | ${second.id} |
      | name | Cycle second |
    When I get a shapeCircle with id ${second.id}
    Then the response status is 200
    And the response contains
      | name | Cycle second |
    And the responses are expanded to contain peerOf
    When I get a shapeCircle with id ${second.id}
    Then the response status is 200
    And the response path "peerOf" contains 1 element
    And the response path "peerOf" contains element with
      | id | ${first.id} |
