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
      | tags | ['${retained.id}', [name: 'Created first'], [name: 'Created second']] |
    Then the request succeeds
    And the responses are expanded to contain tags
    When I get a shapeArticle with id ${article.id}
    Then the response status is 200
    And the response contains
      | name | Updated |
    And the response path "tags" contains 3 elements
    And the response path "tags" contains element with
      | id | ${retained.id} |
      | name | Retained |
    And the response path "tags" contains element with
      | name | Created first |
    And the response path "tags" contains element with
      | name | Created second |
    When I get a shapeTag with id ${removed.id}
    Then the response status is 200
    And the response contains
      | name | Removed |

  @rest @spring-only
  Scenario: Mix existing and new targets with ALL cascade on update
    Given I create a shapeCascadeTarget as retained with
      | name | Retained ALL |
    And the request succeeds
    And I create a shapeCascadeTarget as removed with
      | name | Removed ALL |
    And the request succeeds
    And I create a shapeCascadeAll as article with
      | name | Original ALL |
      | targets | ['${retained.id}', '${removed.id}'] |
    And the request succeeds
    When I update a shapeCascadeAll with id ${article.id} with
      | name | Updated ALL |
      | targets | ['${retained.id}', [name: 'Created ALL first'], [name: 'Created ALL second']] |
    Then the request succeeds
    And the responses are expanded to contain targets
    When I get a shapeCascadeAll with id ${article.id}
    Then the response status is 200
    And the response contains
      | name | Updated ALL |
    And the response path "targets" contains 3 elements
    And the response path "targets" contains element with
      | name | Retained ALL |
    And the response path "targets" contains element with
      | name | Created ALL first |
    And the response path "targets" contains element with
      | name | Created ALL second |
    When I get a shapeCascadeTarget with id ${removed.id}
    Then the response status is 404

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
    And the response path "errors" contains element with
      | message | /.*violates foreign key constraint "shape_cascade_remove_targets_target_id_fkey".*/ |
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

  Scenario: A nested target that carries changes is updated through its owner
    Given I create a shapeTag as first with
      | name | Nested original |
    And the request succeeds
    And I create a shapeArticle as article with
      | name | Nested owner |
      | tags | ['${first.id}'] |
    And the request succeeds
    When I update a shapeArticle with id ${article.id} from shape-article-update-tag.json
    Then the request succeeds
    And the responses are expanded to contain tags
    When I get a shapeArticle with id ${article.id}
    Then the response status is 200
    And the response path "tags" contains 1 element
    And the response path "tags" contains element with
      | id | ${first.id} |
      | name | Renamed through article |
    When I get a shapeTag with id ${first.id}
    Then the response status is 200
    And the response contains
      | name | Renamed through article |

  # Two inline children without ids are distinct records, even with the same content.
  Scenario: Repeating an inline child creates distinct records
    When I create a shapeArticle as article with
      | name | Duplicate children |
      | tags | [ [ name: 'Copy' ], [ name: 'Copy' ] ] |
    Then the request succeeds
    And the responses are expanded to contain tags
    When I get a shapeArticle with id ${article.id}
    Then the response status is 200
    And the response path "tags" contains 2 elements
    When I list the shapeTags
    Then the response status is 200
    And the response contains
      | total | 2 |
