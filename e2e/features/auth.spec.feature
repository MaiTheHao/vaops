# E2E test conventions:
# - Every scenario must be independent and safe to run in parallel.
# - Generate unique account names using UUID (do not rely solely on Date.now()).
# - Prefer stable selectors (data-testid, id, role); only assert exact text when testing copy or i18n.
# - Use auto-waiting / web-first assertions; avoid hardcoded sleeps.
# - Verify both URL and reloaded state after auth state changes (login/logout).
# - Isolate or clean up test accounts created during execution.

Feature: Authentication Flow

  Scenario: Default redirect and login form render
    Given the user is unauthenticated
    When the user navigates to "/"
    Then the browser should redirect to "/auth"
    And the "#accountName" input should be visible
    And the "#password" input should be visible
    And the login submit button should be visible

  Scenario: Language switching (i18n) on the Auth page
    Given the user navigates to "/auth" in the default Vietnamese locale
    Then the login button label should be "Đăng nhập hệ thống"
    When the user clicks the "EN" language button
    Then the login button label should be "Log in"
    When the user reloads the page
    Then the selected language state should match the application design
    When the user clicks the "VI" language button
    Then the login button label should be "Đăng nhập hệ thống"

  Scenario: Register a new account successfully
    Given the user is on "/auth"
    When the user switches to registration mode
    Then the "#displayName" and "#confirmPassword" inputs should be visible
    When the user fills in a unique account name, a valid display name, and matching passwords
    And submits the registration form
    Then the form should return to login mode
    And the "#displayName" input should not exist in the DOM

  Scenario: Reject registration for a duplicate account
    Given an account with a unique account name already exists
    And the user is on "/auth" in registration mode
    When the user submits the registration form with that same account name
    Then an error dialog or message for duplicate account should be visible
    And the user should remain on the registration form

  Scenario Outline: Validate registration form inputs
    Given the user is on "/auth" in registration mode
    When the user submits with "<case>"
    Then a validation error should be shown
    And the user should remain in registration mode

    Examples:
      | case                        |
      | empty required fields       |
      | mismatched passwords        |
      | weak password (if enforced) |

  Scenario: Login, persist session across reload, and logout
    Given a valid account exists
    And the user is on "/auth"
    When the user logs in with the valid account credentials
    Then the authenticated profile view should display the user's display name and "@<account>"
    When the user reloads the page
    Then the user should remain authenticated on the profile view
    When the user clicks the logout button
    Then the browser should redirect to "/auth"
    And the login button should be visible
    When the user reloads the page
    Then the user should still be unauthenticated on "/auth"

  Scenario: Show error dialog on invalid credentials
    Given the user is on "/auth"
    When the user logs in with a non-existent account or wrong password
    Then the "app-generic-dialog" error dialog should be visible
    When the user clicks the close button on the dialog
    Then the "app-generic-dialog" dialog should be removed from the DOM

  Scenario: Validate empty login form submission
    Given the user is on "/auth"
    When the user submits the login form with empty accountName or password
    Then a validation warning should be visible
    And the browser should stay on "/auth"

  Scenario: Protect internal routes (Auth Guard)
    Given the user is unauthenticated
    When the user navigates directly to a protected route such as "/profile" or "/home"
    Then the browser should redirect to "/auth"

  Scenario: Handle server or network errors gracefully
    Given the user is on "/auth"
    And the login API is mocked to return HTTP 500
    When the user submits the login form with any credentials
    Then a user-friendly error dialog should be visible
    And the UI should remain responsive after closing the dialog