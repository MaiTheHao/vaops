# E2E test conventions:
# - Every scenario must be independent and safe to run in parallel.
# - Generate unique account names using UUID (do not rely solely on Date.now()).
# - Prefer stable selectors (data-testid, id, role); only assert exact text when testing copy or i18n.
# - Use auto-waiting / web-first assertions; avoid hardcoded sleeps.
# - Verify both URL and reloaded state after auth state changes (login/logout).
# - Isolate or clean up test accounts created during execution.

@mobile @responsive
Feature: Mobile navigation and responsive layout

  Background:
    Given the seeded ADMIN account is logged in on a 390x844 viewport

  Scenario: Mobile drawer navigation works on a narrow viewport
    When the user visits "/home"
    Then the app shell topbar should be visible
    And the sidebar should be hidden
    And the page should not overflow horizontally
    When the user clicks the "Mở thanh điều hướng" button
    Then the mobile drawer should be visible
    When the user clicks the "Hồ sơ cá nhân" link in the drawer
    Then the browser should navigate to "/profile"
    And the "profile-summary" section should be visible
    And the page should not overflow horizontally

  Scenario Outline: Admin management table does not overflow horizontally on mobile
    When the user navigates to "<route>"
    Then the "<table>" should be rendered
    And the page should not overflow horizontally

    Examples:
      | route        | table             |
      | /users       | users-table       |
      | /roles       | roles-table       |
      | /permissions | permissions-table |

  @auth
  Scenario: User can log out from the mobile user menu
    Given the user is on "/home"
    When the user opens the "user-menu-btn" menu
    Then the "logout-btn" should be visible
    When the user clicks "logout-btn"
    Then the browser should redirect to "/auth"
    When the user reloads the page
    Then the browser should remain on "/auth"
    And the login form should be visible
