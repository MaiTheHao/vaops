# E2E test conventions:
# - Every scenario must be independent and safe to run in parallel.
# - Generate unique account names using UUID (do not rely solely on Date.now()).
# - Prefer stable selectors (data-testid, id, role); only assert exact text when testing copy or i18n.
# - Use auto-waiting / web-first assertions; avoid hardcoded sleeps.
# - Verify both URL and reloaded state after auth state changes (login/logout).
# - Isolate or clean up test accounts created during execution.

@admin @permissions
Feature: Permission administration (ADMIN+)

  Background:
    Given a signed-in ADMIN is on "/permissions"
    And the "permission-row" list is visible

  Scenario: ADMIN creates a permission with live label preview and finds it by search
    Given a unique permission resource name is prepared
    When the user clicks "permissions-create-btn"
    Then the "permission-form-modal" dialog should be visible
    When the user fills the resource name, action "read" and a description
    Then the form should preview the uppercase permission label
    When the user clicks "permission-submit-btn"
    Then the confirmation message for creating that permission should be visible
    When the user searches "permissions-search" by the resource name
    Then exactly one "permission-row" should be visible
    And it should contain the created permission label

  Scenario: ADMIN edits a permission description
    Given an isolated managed permission exists and is visible in the list
    When the user clicks "permission-edit-btn" on that permission row
    Then the "permission-form-modal" dialog should be visible
    When the user updates the description and clicks "permission-submit-btn"
    Then the confirmation message for updating that permission should be visible
    And the permission row should display the updated description

  Scenario: ADMIN deletes a permission with confirmation
    Given an isolated managed permission exists and is visible in the list
    When the user clicks "permission-delete-btn" on that permission row
    Then the "app-generic-dialog" confirmation dialog should be visible
    When the user clicks "dialog-confirm-btn"
    Then the confirmation message for deleting that permission should be visible
    And no "permission-row" should remain for that permission

  Scenario: ADMIN filters permissions by resource
    Given the resource filter options are loaded from the permission catalog
    When the user clears the "permissions-search" input
    Then the "permissions-resource-filter" should contain an option with value "USER"
    When the user selects resource "USER" in "permissions-resource-filter"
    Then the first visible "permission-row" should contain "USER"
