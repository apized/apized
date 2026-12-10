Feature: Stale relationship updates

  Background:
    Given I login as admin

  Scenario: An update with a stale version does not change links
    Given I create a shapeTag as first with
      | name | Stale first |
    And the request succeeds
    And I create a shapeTag as second with
      | name | Stale second |
    And the request succeeds
    And I create a shapeArticle as article with
      | name | Stale article |
      | tags | ['${first.id}'] |
    And the request succeeds
    And I update a shapeArticle with id ${article.id} with
      | name | Updated once |
    And the request succeeds
    When I update a shapeArticle with id ${article.id} from shape-article-stale-tags.json
    Then the response status is 409
    And the response path "errors" contains 1 element
    And the responses are expanded to contain tags
    When I get a shapeArticle with id ${article.id}
    Then the response status is 200
    And the response contains
      | name | Updated once |
    And the response path "tags" contains 1 element
    And the response path "tags" contains element with
      | id | ${first.id} |
      | name | Stale first |
