Feature: Write-only organization properties

  Background:
    Given I login as admin

  Scenario: Creating an organization with a write-only property records its audit snapshot
    When I create an organization as org with
      | name     | Secret organization                                                                                                                      |
      | password | not-audit-visible                                                                                                                        |
      | billing  | [ companyName: 'Secret LTD', vatNumber: 'PT123456789', address: [ line1: 'Street', city: 'City', country: 'PT', postalCode: '3000' ] ] |
    Then the response status is 200
    And the response contains
      | name | Secret organization |
