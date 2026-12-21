# E2E test conventions:
# - Every scenario must be independent and safe to run in parallel.
# - Generate unique account names using UUID (do not rely solely on Date.now()).
# - Prefer stable selectors (data-testid, id, role); only assert exact text when testing copy or i18n.
# - Use auto-waiting / web-first assertions; avoid hardcoded sleeps.
# - Verify both URL and reloaded state after auth state changes (login/logout).
# - Isolate or clean up test accounts created during execution.

@shell
Feature: Authenticated app shell and home page

  # "/home" renders the IAM dashboard inside the authenticated app shell.

  @auth
  Scenario: Signed-in USER lands on "/home" with USER-only navigation
    Given a unique USER account exists
    When the user logs in with valid credentials
    Then the browser should land on "/home"
    And the app shell topbar, sidebar and user menu should be visible
    And the sidebar should show links "Tổng quan" and "Hồ sơ cá nhân"
    And the sidebar should not show links "Người dùng", "Vai trò" or "Quyền"
    And the "/home" dashboard summary widgets should be visible
    And the "quick-action-profile" quick action should be visible
    And the "quick-action-users" quick action should not be visible
    When the user reloads the page
    Then the browser should remain on "/home"

  Scenario: USER is redirected away from admin routes by the route guard
    Given a unique USER account exists and is logged in
    When the user navigates directly to "/users"
    Then the browser should redirect to "/home"
    And the message "Bạn không có quyền truy cập chức năng này." should be visible

  @i18n
  Scenario: Language switching from the topbar updates shell navigation labels
    Given a unique USER account exists and is logged in on "/home"
    And the default locale is Vietnamese
    Then the sidebar should show links "Tổng quan" and "Hồ sơ cá nhân"
    When the user clicks the "topbar-lang-en" button
    Then the sidebar should show links "Overview" and "My profile"
    When the user clicks the "topbar-lang-vi" button
    Then the sidebar should show links "Tổng quan" and "Hồ sơ cá nhân"

  @admin
  Scenario: ADMIN sees admin navigation links in the sidebar
    Given the seeded ADMIN account is logged in
    When the user visits "/home"
    Then the sidebar should show links "Người dùng", "Vai trò" and "Quyền"
