# E2E test conventions:
# - Every scenario must be independent and safe to run in parallel.
# - Generate unique account names using UUID (do not rely solely on Date.now()).
# - Prefer stable selectors (data-testid, id, role); only assert exact text when testing copy or i18n.
# - Use auto-waiting / web-first assertions; avoid hardcoded sleeps.
# - Verify both URL and reloaded state after auth state changes (login/logout).
# - Isolate or clean up test accounts created during execution.

@profile
Feature: Profile management for signed-in user

  Scenario: Profile overview renders and inline validation resets the form
    Given a unique USER account exists with its initial display name
    And that user is logged in
    When the user navigates to "/profile"
    Then the "profile-summary" and "profile-security" sections should be visible
    And the "profile-display-name-input" should contain the initial display name
    When the user clears "profile-display-name-input" and clicks "profile-save-btn"
    Then the validation message "Vui lòng nhập tên hiển thị." should be visible
    When the user clicks "profile-reset-btn"
    Then the "profile-display-name-input" should be restored to the initial display name

  Scenario: Editing the profile updates the shell identity and persists across reload
    Given a unique USER account exists with its initial display name
    And that user is logged in on "/profile"
    When the user enters "E2E Profile Updated" as the display name
    And the user enters "https://example.com/e2e-avatar.png" as the avatar URL
    Then the "profile-edit-card" should show "E2E Profile Updated"
    When the user clicks "profile-save-btn"
    Then the success message "Cập nhật hồ sơ thành công." should be visible
    And the "user-menu-btn" should contain "E2E Profile Updated"
    When the user reloads the page
    Then the "profile-display-name-input" should still contain "E2E Profile Updated"

  Scenario: Clearing the avatar URL persists an empty value
    Given a unique USER account exists with a saved avatar URL
    And that user is logged in on "/profile"
    When the user clears "profile-avatar-url-input" and clicks "profile-save-btn"
    Then the success message "Cập nhật hồ sơ thành công." should be visible
    And the "profile-avatar-url-input" should be empty
    When the user reloads the page
    Then the "profile-avatar-url-input" should still be empty

  @auth
  Scenario: Password change validates confirmation, succeeds and works on next login
    Given a unique USER account exists with a known password and display name
    And that user is logged in on "/profile"
    When the user fills the old password with the current password
    And fills the new password with "NewPass@1234"
    And fills the confirm password with "Mismatch@123"
    And clicks "profile-password-submit"
    Then the validation message "Mật khẩu xác nhận không khớp." should be visible
    When the user fills the confirm password with "NewPass@1234"
    And clicks "profile-password-submit"
    Then the success message "Đổi mật khẩu thành công." should be visible
    And the "profile-old-password" input should be cleared
    When the user logs out and logs in again with "NewPass@1234"
    Then the browser should land on "/home"
    And the "user-menu-btn" should contain that user's display name

  @auth @destructive
  Scenario: Deleting the account requires confirmation and signs the user out
    Given a unique USER account exists
    And that user is logged in on "/profile"
    When the user clicks "profile-delete-btn"
    Then the "app-generic-dialog" confirmation dialog should be visible
    When the user clicks "dialog-confirm-btn"
    Then the browser should redirect to "/auth"
    And the "#accountName" login input should be visible
    When the user reloads the page
    Then the browser should remain on "/auth"
    And the "#accountName" login input should be visible
