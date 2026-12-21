package c4f.vannang.vaops.module.iam.infrastructure.web.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import c4f.vannang.vaops.core.web.filter.AuthenticationFilter;
import c4f.vannang.vaops.module.iam.infrastructure.web.dto.RoleSummaryWebResponse;
import c4f.vannang.vaops.module.iam.infrastructure.web.dto.UserWebResponseDto;
import c4f.vannang.vaops.module.iam.infrastructure.web.mapper.IdentityWebMapper;
import c4f.vannang.vaops.module.iam.internal.domain.Role;
import c4f.vannang.vaops.module.iam.internal.domain.User;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.AccountName;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.PasswordHash;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.RoleCode;
import c4f.vannang.vaops.module.iam.internal.dto.CreateUserCommand;
import c4f.vannang.vaops.module.iam.internal.dto.UpdateUserCommand;
import c4f.vannang.vaops.module.iam.internal.dto.UserWithRoles;
import c4f.vannang.vaops.module.iam.internal.service.UserService;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(UserController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(UserControllerAuthorizationTest.MethodSecurityConfig.class)
class UserControllerAuthorizationTest {

  @TestConfiguration
  @EnableMethodSecurity
  static class MethodSecurityConfig {
  }

  @Autowired
  private MockMvc mockMvc;

  @MockitoBean
  private UserService userService;

  @MockitoBean
  private IdentityWebMapper mapper;

  @MockitoBean
  private AuthenticationFilter authenticationFilter;

  private UUID userId;
  private UUID roleId;
  private User user;
  private Role role;
  private UserWithRoles details;
  private UserWebResponseDto userDto;

  @BeforeEach
  void setUp() {
    userId = UUID.randomUUID();
    roleId = UUID.randomUUID();
    user = User.register(new AccountName("john_doe"), new PasswordHash("encoded"), null, null);
    user.setId(userId);
    role = Role.create(new RoleCode("USER"), "Standard User");
    role.setId(roleId);
    details = new UserWithRoles(user, List.of(role));
    userDto = new UserWebResponseDto(
        userId, "john_doe", null, null, true,
        List.of(new RoleSummaryWebResponse(roleId, "USER", "Standard User")),
        null, null, null);
  }

  private void stubCreateSuccess() {
    when(mapper.toCreateUserCommand(any(), any())).thenReturn(new CreateUserCommand(
        "jane_doe", "Jane@12345", "Jane Doe", null, null, true, null));
    when(userService.createUser(any())).thenReturn(details);
    when(mapper.toUserWebResponseDto(details)).thenReturn(userDto);
  }

  private void stubUpdateSuccess() {
    when(mapper.toUpdateUserCommand(eq(userId), any(), any()))
        .thenReturn(new UpdateUserCommand(userId, "New Name", null, null, null, null));
    when(userService.updateUser(any())).thenReturn(details);
    when(mapper.toUserWebResponseDto(details)).thenReturn(userDto);
  }

  @Test
  @WithMockUser(authorities = "USER:CREATE")
  @DisplayName("POST /users rejects roleIds without USER:MANAGE_ROLE")
  void createUser_withRoleIdsWithoutManageRole_returns403() throws Exception {
    mockMvc.perform(post("/api/v1/iam/users")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"accountName\":\"jane_doe\",\"password\":\"Jane@12345\","
                + "\"roleIds\":[\"" + roleId + "\"]}"))
        .andExpect(status().isForbidden());

    verify(userService, never()).createUser(any());
  }

  @Test
  @WithMockUser(authorities = "USER:CREATE")
  @DisplayName("POST /users allows creating without roleIds")
  void createUser_withoutRoleIds_returns201() throws Exception {
    stubCreateSuccess();

    mockMvc.perform(post("/api/v1/iam/users")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"accountName\":\"jane_doe\",\"password\":\"Jane@12345\"}"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.accountName").value("john_doe"));
  }

  @Test
  @WithMockUser(authorities = "USER:CREATE")
  @DisplayName("POST /users allows creating with empty roleIds (default role)")
  void createUser_withEmptyRoleIds_returns201() throws Exception {
    stubCreateSuccess();

    mockMvc.perform(post("/api/v1/iam/users")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"accountName\":\"jane_doe\",\"password\":\"Jane@12345\","
                + "\"roleIds\":[]}"))
        .andExpect(status().isCreated());
  }

  @Test
  @WithMockUser(authorities = {"USER:CREATE", "USER:MANAGE_ROLE"})
  @DisplayName("POST /users allows roleIds with USER:MANAGE_ROLE")
  void createUser_withRoleIdsAndManageRole_returns201() throws Exception {
    stubCreateSuccess();

    mockMvc.perform(post("/api/v1/iam/users")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"accountName\":\"jane_doe\",\"password\":\"Jane@12345\","
                + "\"roleIds\":[\"" + roleId + "\"]}"))
        .andExpect(status().isCreated());
  }

  @Test
  @WithMockUser(roles = "SUPER_ADMIN")
  @DisplayName("POST /users allows roleIds for SUPER_ADMIN")
  void createUser_withRoleIdsAsSuperAdmin_returns201() throws Exception {
    stubCreateSuccess();

    mockMvc.perform(post("/api/v1/iam/users")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"accountName\":\"jane_doe\",\"password\":\"Jane@12345\","
                + "\"roleIds\":[\"" + roleId + "\"]}"))
        .andExpect(status().isCreated());
  }

  @Test
  @WithMockUser(authorities = "USER:UPDATE")
  @DisplayName("PUT /users/{id} rejects changing roleIds without USER:MANAGE_ROLE")
  void updateUser_withRoleIdsWithoutManageRole_returns403() throws Exception {
    mockMvc.perform(put("/api/v1/iam/users/{id}", userId)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"roleIds\":[\"" + roleId + "\"]}"))
        .andExpect(status().isForbidden());

    verify(userService, never()).updateUser(any());
  }

  @Test
  @WithMockUser(authorities = "USER:UPDATE")
  @DisplayName("PUT /users/{id} rejects clearing roleIds without USER:MANAGE_ROLE")
  void updateUser_withEmptyRoleIdsWithoutManageRole_returns403() throws Exception {
    mockMvc.perform(put("/api/v1/iam/users/{id}", userId)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"roleIds\":[]}"))
        .andExpect(status().isForbidden());

    verify(userService, never()).updateUser(any());
  }

  @Test
  @WithMockUser(authorities = "USER:UPDATE")
  @DisplayName("PUT /users/{id} allows profile update without roleIds")
  void updateUser_withoutRoleIds_returns200() throws Exception {
    stubUpdateSuccess();

    mockMvc.perform(put("/api/v1/iam/users/{id}", userId)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"displayName\":\"New Name\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(userId.toString()));
  }

  @Test
  @WithMockUser(authorities = {"USER:UPDATE", "USER:MANAGE_ROLE"})
  @DisplayName("PUT /users/{id} allows roleIds with USER:MANAGE_ROLE")
  void updateUser_withRoleIdsAndManageRole_returns200() throws Exception {
    stubUpdateSuccess();

    mockMvc.perform(put("/api/v1/iam/users/{id}", userId)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"roleIds\":[\"" + roleId + "\"]}"))
        .andExpect(status().isOk());
  }

  @Test
  @WithMockUser(roles = "SUPER_ADMIN")
  @DisplayName("PUT /users/{id} allows roleIds for SUPER_ADMIN")
  void updateUser_withRoleIdsAsSuperAdmin_returns200() throws Exception {
    stubUpdateSuccess();

    mockMvc.perform(put("/api/v1/iam/users/{id}", userId)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"roleIds\":[\"" + roleId + "\"]}"))
        .andExpect(status().isOk());
  }
}
