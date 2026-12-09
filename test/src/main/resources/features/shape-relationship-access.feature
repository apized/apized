Feature: Relationship access boundaries

  Background:
    Given I login as admin
    And I create a shapeTag as tag with
      | name | Protected tag |
    And the request succeeds
    And I create a shapeArticle as article with
      | name | Protected article |
      | tags | ['${tag.id}'] |
    And the request succeeds

  # The author may manage articles but has no permission over tags, so linking an
  # existing tag must not be allowed as a side effect of updating the article.
  Scenario: Linking a tag the user cannot access is rejected
    Given I login as author
    When I update a shapeArticle with id ${article.id} with
      | tags | ['${tag.id}', [name: 'Smuggled tag']] |
    Then the request fails
    Given I login as admin
    And the responses are expanded to contain tags
    When I get a shapeArticle with id ${article.id}
    Then the response status is 200
    And the response path "tags" contains 1 element
    And the response path "tags" contains element with
      | id | ${tag.id} |
      | name | Protected tag |
    When I list the shapeTags
    Then the response status is 200
    And the response path "content" contains 1 element

  Scenario: The author can update the article without touching its tags
    Given I login as author
    When I update a shapeArticle with id ${article.id} with
      | name | Renamed by author |
    Then the request succeeds
    And the responses are expanded to contain tags
    When I get a shapeArticle with id ${article.id}
    Then the response status is 200
    And the response contains
      | name | Renamed by author |
    And the response path "tags" contains 1 element
    And the response path "tags" contains element with
      | name | Protected tag |
