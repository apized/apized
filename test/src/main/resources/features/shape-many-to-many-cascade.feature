Feature: Cascading many-to-many relationship shapes

  Background:
    Given I login as admin

  @rest @spring-only
  Scenario: Create with a new inline cascading target
    When I create a shapeCascadeAll as record with
      | name | Inline cascade |
      | targets | [ [ name: 'Inline target' ] ] |
    Then the request succeeds
    And the responses are expanded to contain targets
    When I get a shapeCascadeAll with id ${record.id}
    Then the response status is 200
    And the response path "targets" contains 1 element
    And the response path "targets" contains element with
      | name | Inline target |

  @rest @spring-only
  Scenario: Add an existing cascading target on update
    Given I create a shapeCascadeTarget as target with
      | name | Added target |
    And the request succeeds
    And I create a shapeCascadeAll as record with
      | name | Updated cascade |
      | targets | [] |
    And the request succeeds
    When I update a shapeCascadeAll with id ${record.id} with
      | targets | ['${target.id}'] |
    Then the request succeeds
    And the responses are expanded to contain targets
    When I get a shapeCascadeAll with id ${record.id}
    Then the response status is 200
    And the response path "targets" contains 1 element
    And the response path "targets" contains element with
      | name | Added target |

  @rest @spring-only
  Scenario: Deleting an ALL-cascade owner deletes its unshared target
    Given I create a shapeCascadeTarget as target with
      | name | Delete target |
    And the request succeeds
    And I create a shapeCascadeAll as record with
      | name | Delete owner |
      | targets | ['${target.id}'] |
    And the request succeeds
    When I delete a shapeCascadeAll with id ${record.id}
    Then the request succeeds
    When I get a shapeCascadeTarget with id ${target.id}
    Then the response status is 404

  Scenario Outline: Deleting an owner deletes its unshared target
    Given I create a shapeCascadeTarget as target with
      | name | Delete target |
    And the request succeeds
    And I create a <owner> as record with
      | name | Delete owner |
      | targets | ['${target.id}'] |
    And the request succeeds
    When I delete a <owner> with id ${record.id}
    Then the request succeeds
    When I get a shapeCascadeTarget with id ${target.id}
    Then the response status is 404
    When I get a <owner> with id ${record.id}
    Then the response status is 404

    Examples:
      | owner              |
      | shapeCascadeRemove |

    @rest @spring-only
    Examples:
      | owner           |
      | shapeCascadeAll |

  Scenario Outline: Removing a link deletes its unshared target
    Given I create a shapeCascadeTarget as target with
      | name | Removed target |
    And the request succeeds
    And I create a <owner> as record with
      | name | Updated owner |
      | targets | ['${target.id}'] |
    And the request succeeds
    When I update a <owner> with id ${record.id} with
      | targets | [] |
    Then the request succeeds
    And the responses are expanded to contain targets
    When I get a <owner> with id ${record.id}
    Then the response status is 200
    And the response path "targets" contains 0 elements
    When I get a shapeCascadeTarget with id ${target.id}
    Then the response status is 404

    Examples:
      | owner              |
      | shapeCascadeRemove |

    @rest @spring-only
    Examples:
      | owner           |
      | shapeCascadeAll |

  Scenario Outline: Deleting an owner with a shared target fails atomically
    Given I create a shapeCascadeTarget as target with
      | name | Shared target |
    And the request succeeds
    And I create a <owner> as first with
      | name | First owner |
      | targets | ['${target.id}'] |
    And the request succeeds
    And I create a <owner> as second with
      | name | Second owner |
      | targets | ['${target.id}'] |
    And the request succeeds
    When I delete a <owner> with id ${first.id}
    Then the request fails
    And the responses are expanded to contain targets
    When I get a <owner> with id ${first.id}
    Then the response status is 200
    And the response path "targets" contains 1 element
    And the response path "targets" contains element with
      | name | Shared target |
    When I get a <owner> with id ${second.id}
    Then the response status is 200
    And the response path "targets" contains 1 element
    And the response path "targets" contains element with
      | name | Shared target |
    When I get a shapeCascadeTarget with id ${target.id}
    Then the response status is 200
    And the response contains
      | name | Shared target |

    Examples:
      | owner              |
      | shapeCascadeRemove |

    @rest @spring-only
    Examples:
      | owner           |
      | shapeCascadeAll |

  Scenario Outline: Removing a shared target fails atomically
    Given I create a shapeCascadeTarget as target with
      | name | Shared target |
    And the request succeeds
    And I create a <owner> as first with
      | name | First owner |
      | targets | ['${target.id}'] |
    And the request succeeds
    And I create a <owner> as second with
      | name | Second owner |
      | targets | ['${target.id}'] |
    And the request succeeds
    When I update a <owner> with id ${first.id} with
      | targets | [] |
    Then the request fails
    And the responses are expanded to contain targets
    When I get a <owner> with id ${first.id}
    Then the response status is 200
    And the response path "targets" contains 1 element
    And the response path "targets" contains element with
      | name | Shared target |
    When I get a <owner> with id ${second.id}
    Then the response status is 200
    And the response path "targets" contains 1 element
    And the response path "targets" contains element with
      | name | Shared target |
    When I get a shapeCascadeTarget with id ${target.id}
    Then the response status is 200
    And the response contains
      | name | Shared target |

    Examples:
      | owner              |
      | shapeCascadeRemove |

    @rest @spring-only
    Examples:
      | owner           |
      | shapeCascadeAll |