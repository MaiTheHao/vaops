# E2E test conventions:
# - Every scenario must be independent and safe to run in parallel.
# - Generate unique account names using UUID (do not rely solely on Date.now()).
# - Prefer stable selectors (data-testid, id, role); only assert exact text when testing copy or i18n.
# - Use auto-waiting / web-first assertions; avoid hardcoded sleeps.
# - Verify both URL and reloaded state after auth state changes (login/logout).
# - Isolate or clean up test accounts created during execution.

@auth @session
Feature: Session expiry handling

  Scenario: Expired session redirects to "/auth" with notice and returns to the intended page after login
    Given a unique USER account exists
    And that user is logged in on "/profile"
    And the "profile-summary" section is visible
    When the session auth cookies are cleared to simulate an expired or revoked session
    And the user saves the profile form on "/profile"
    Then the browser should redirect to "/auth?returnUrl=%2Fprofile"
    And the message "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại." should be visible
    And the "#accountName" login input should be visible
    When the user logs in again with valid credentials
    Then the browser should return to "/profile"
    When the user reloads the page
    Then the browser should remain on "/profile"
    And the "profile-summary" section should be visible
