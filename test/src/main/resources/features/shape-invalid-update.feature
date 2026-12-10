Feature: Invalid and duplicate relationship references

  Background:
    Given I login as admin

  Scenario: Creating with an unknown target id fails without persisting
    Given I create a shapeTag as retained with
      | name | Retained invalid |
    And the request succeeds
    When I create a shapeArticle as article with
      | name | Must not persist |
      | tags | ['${retained.id}', 'f2f0c0de-0000-4000-8000-000000000000'] |
    Then the request fails
    When I list the shapeArticles
    Then the response status is 200
    And the response contains
      | total | 0 |
    When I get a shapeTag with id ${retained.id}
    Then the response status is 200
    And the response contains
      | name | Retained invalid |

  # Unknown ids are rejected while the request body is deserialized, so the update
  # never reaches the service and the stored scalar and link values stay unchanged.
  Scenario: Updating with an unknown target id fails without changing links
    Given I create a shapeTag as retained with
      | name | Retained invalid |
    And the request succeeds
    And I create a shapeArticle as article with
      | name | Invalid article |
      | tags | ['${retained.id}'] |
    And the request succeeds
    When I update a shapeArticle with id ${article.id} with
      | name | Must not change |
      | tags | ['${retained.id}', 'f2f0c0de-0000-4000-8000-000000000000'] |
    Then the request fails
    And the responses are expanded to contain tags
    When I get a shapeArticle with id ${article.id}
    Then the response status is 200
    And the response contains
      | name | Invalid article |
    And the response path "tags" contains 1 element
    And the response path "tags" contains element with
      | id | ${retained.id} |
      | name | Retained invalid |

  # A repeated reference to the same persisted target describes a single link.
  Scenario: Listing the same existing target twice keeps a single link
    Given I create a shapeTag as repeated with
      | name | Repeated tag |
    And the request succeeds
    And I create a shapeArticle as article with
      | name | Repeated article |
      | tags | ['${repeated.id}'] |
    And the request succeeds
    When I update a shapeArticle with id ${article.id} with
      | tags | ['${repeated.id}', '${repeated.id}'] |
    Then the request succeeds
    And the responses are expanded to contain tags
    When I get a shapeArticle with id ${article.id}
    Then the response status is 200
    And the response contains
      | name | Repeated article |
    And the response path "tags" contains 1 element
    And the response path "tags" contains element with
      | id | ${repeated.id} |
      | name | Repeated tag |

  # Spring rejects a malformed relationship id as a client error. Micronaut still
  # reports a server error for the same request, which is a known gap.
  @rest @spring-only
  Scenario: A relationship search with a malformed id is a client error
    When I list the employees with query parameters
      | search | department=not-a-uuid |
    Then the response status is 400
