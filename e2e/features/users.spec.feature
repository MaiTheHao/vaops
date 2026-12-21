# E2E test conventions:
# - Every scenario must be independent and safe to run in parallel.
# - Generate unique account names using UUID (do not rely solely on Date.now()).
# - Prefer stable selectors (data-testid, id, role); only assert exact text when testing copy or i18n.
# - Use auto-waiting / web-first assertions; avoid hardcoded sleeps.
# - Verify both URL and reloaded state after auth state changes (login/logout).
# - Isolate or clean up test accounts created during execution.

@admin @users
Feature: User administration (ADMIN+)

  Background:
    Given a signed-in ADMIN is on "/users"
    And the "user-row" list is visible

  Scenario: ADMIN creates a new user and finds it by search
    Given a unique account name and display name are prepared
    When the user clicks "users-create-btn"
    Then the "user-form-modal" dialog should be visible
    When the user fills the account name, password and display name and clicks "user-submit-btn"
    Then the confirmation message for creating that user should be visible
    When the user searches "users-search" by the new account name
    Then exactly one "user-row" should be visible
    And it should contain the display name and prefixed account name

  Scenario: ADMIN edits a user's display name
    Given an isolated managed user exists and is visible in the list
    When the user clicks "user-edit-btn" on that user row
    Then the "user-form-modal" dialog should be visible
    When the user updates the display name and clicks "user-submit-btn"
    Then the confirmation message for updating that user should be visible
    And the user row should display the updated display name

  Scenario: ADMIN assigns roles to a user via the dedicated modal
    Given an isolated managed user exists and is visible in the list
    When the user clicks "user-roles-btn" on that user row
    Then the "user-roles-modal" dialog should be visible
    When the user checks the "ADMIN" checkbox
    Then the "user-roles-save-btn" should be enabled
    When the user clicks "user-roles-save-btn"
    Then the confirmation message for updating that user's roles should be visible
    And the user row should contain both "ADMIN" and "USER"

  Scenario: ADMIN deactivates a user with confirmation
    Given an isolated managed user exists and is visible in the list
    When the user clicks "user-toggle-btn" on that user row
    Then the "app-generic-dialog" confirmation dialog should be visible
    When the user clicks "dialog-confirm-btn"
    Then the confirmation message for deactivating that user should be visible
    And the user row should show the "Vô hiệu" status

  Scenario: ADMIN views user details in a modal and closes it
    Given an isolated managed user exists and is visible in the list
    When the user clicks "user-view-btn" on that user row
    Then the "user-detail-modal" dialog should be visible
    And it should contain that user's prefixed account name
    When the user clicks "user-detail-close"
    Then the "user-detail-modal" should be removed from the DOM

  Scenario: ADMIN soft deletes a user with confirmation
    Given an isolated managed user exists and is visible in the list
    When the user clicks "user-delete-btn" on that user row
    Then the "app-generic-dialog" confirmation dialog should be visible
    When the user clicks "dialog-confirm-btn"
    Then the confirmation message for deleting that user should be visible
    And no "user-row" should remain for that user
