Feature: Many-to-many relationship shapes

  Background:
    Given I login as admin

  Scenario: Create an article with a new inline tag
    When I create a shapeArticle as article with
      | name | Inline article |
      | tags | [ [ name: 'Inline tag' ] ] |
    Then the request succeeds
    And the responses are expanded to contain tags
    When I get a shapeArticle with id ${article.id}
    Then the response status is 200
    And the response path "tags" contains 1 element
    And the response path "tags" contains element with
      | name | Inline tag |

  Scenario: Link an existing tag to an article
    Given I create a shapeTag as tag with
      | name | Existing tag |
    And the request succeeds
    When I create a shapeArticle as article with
      | name | Linked article |
      | tags | ['${tag.id}'] |
    Then the request succeeds
    And the responses are expanded to contain tags
    When I get a shapeArticle with id ${article.id}
    Then the response status is 200
    And the response path "tags" contains 1 element
    And the response path "tags" contains element with
      | name | Existing tag |

  Scenario: Removing one link preserves the shared tag
    Given I create a shapeTag as first with
      | name | First tag |
    And the request succeeds
    And I create a shapeTag as second with
      | name | Second tag |
    And the request succeeds
    And I create a shapeArticle as article with
      | name | Tagged article |
      | tags | ['${first.id}', '${second.id}'] |
    And the request succeeds
    When I update a shapeArticle with id ${article.id} with
      | tags | ['${first.id}'] |
    Then the request succeeds
    And the responses are expanded to contain tags
    When I get a shapeArticle with id ${article.id}
    Then the response status is 200
    And the response path "tags" contains 1 element
    And the response path "tags" contains element with
      | name | First tag |
    When I get a shapeTag with id ${second.id}
    Then the response status is 200
    And the response contains
      | name | Second tag |

  Scenario: Deleting one article preserves a tag shared with another article
    Given I create a shapeTag as tag with
      | name | Shared tag |
    And the request succeeds
    And I create a shapeArticle as first with
      | name | First article |
      | tags | ['${tag.id}'] |
    And the request succeeds
    And I create a shapeArticle as second with
      | name | Second article |
      | tags | ['${tag.id}'] |
    And the request succeeds
    When I delete a shapeArticle with id ${first.id}
    Then the request succeeds
    And the responses are expanded to contain tags
    When I get a shapeArticle with id ${second.id}
    Then the response status is 200
    And the response path "tags" contains 1 element
    And the response path "tags" contains element with
      | name | Shared tag |
    When I get a shapeTag with id ${tag.id}
    Then the response status is 200
    And the response contains
      | name | Shared tag |

  Scenario: Clearing links preserves the linked tag
    Given I create a shapeTag as tag with
      | name | Retained tag |
    And the request succeeds
    And I create a shapeArticle as article with
      | name | Clear links |
      | tags | ['${tag.id}'] |
    And the request succeeds
    When I update a shapeArticle with id ${article.id} with
      | tags | [] |
    Then the request succeeds
    And the responses are expanded to contain tags
    When I get a shapeArticle with id ${article.id}
    Then the response status is 200
    And the response path "tags" contains 0 elements
    When I get a shapeTag with id ${tag.id}
    Then the response status is 200
    And the response contains
      | name | Retained tag |
