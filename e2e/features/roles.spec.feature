# E2E test conventions:
# - Every scenario must be independent and safe to run in parallel.
# - Generate unique account names using UUID (do not rely solely on Date.now()).
# - Prefer stable selectors (data-testid, id, role); only assert exact text when testing copy or i18n.
# - Use auto-waiting / web-first assertions; avoid hardcoded sleeps.
# - Verify both URL and reloaded state after auth state changes (login/logout).
# - Isolate or clean up test accounts created during execution.

@admin @roles
Feature: Role administration (ADMIN+)

  Background:
    Given a signed-in ADMIN is on "/roles"
    And the "role-row" list is visible

  Scenario: ADMIN creates a role and finds it by search
    Given a unique lowercase role code is prepared
    When the user clicks "roles-create-btn"
    Then the "role-form-modal" dialog should be visible
    When the user fills the role code and a description and clicks "role-submit-btn"
    Then the confirmation message for creating that role should be visible
    When the user searches "roles-search" by the role code
    Then exactly one "role-row" should be visible
    And it should contain the created role code

  Scenario: ADMIN assigns permissions through the permission matrix
    Given an isolated managed role exists and is visible in the list
    When the user clicks "role-permissions-btn" on that role row
    Then the "role-permissions-modal" dialog should be visible
    And the "role-permissions-save-btn" should be disabled
    When the user checks the "USER:READ" checkbox
    Then the "role-permissions-save-btn" should be enabled
    When the user clicks "role-permissions-save-btn"
    Then the confirmation message for updating permissions of that role should be visible
    And the role row should show "1 quyền"

  Scenario: ADMIN edits a role description
    Given an isolated managed role exists and is visible in the list
    When the user clicks "role-edit-btn" on that role row
    Then the "role-form-modal" dialog should be visible
    When the user updates the description and clicks "role-submit-btn"
    Then the confirmation message for updating that role should be visible
    And the role row should display the updated description

  Scenario: ADMIN deletes a role with confirmation
    Given an isolated managed role exists and is visible in the list
    When the user clicks "role-delete-btn" on that role row
    Then the "app-generic-dialog" confirmation dialog should be visible
    When the user clicks "dialog-confirm-btn"
    Then the confirmation message for deleting that role should be visible
    And no "role-row" should remain for that role
