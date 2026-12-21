package c4f.vannang.vaops.module.iam.infrastructure.web.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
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
import c4f.vannang.vaops.shared.dto.PageResponse;
import c4f.vannang.vaops.shared.exception.ResourceNotFoundException;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(UserController.class)
@AutoConfigureMockMvc(addFilters = false)
class UserControllerTest {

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
    role = Role.create(new RoleCode("USER"), "Standard User with basic privileges");
    role.setId(roleId);
    details = new UserWithRoles(user, List.of(role));
    userDto = new UserWebResponseDto(
        userId, "john_doe", null, null, true,
        List.of(new RoleSummaryWebResponse(roleId, "USER", "Standard User with basic privileges")),
        null, null, null);
  }

  @Test
  @DisplayName("GET /api/v1/iam/users/{id} returns 200 with user details and roles")
  void getUser_returnsOk() throws Exception {
    when(userService.getUserDetails(userId)).thenReturn(details);
    when(mapper.toUserWebResponseDto(details)).thenReturn(userDto);

    mockMvc.perform(get("/api/v1/iam/users/{id}", userId))
        .andDo(print())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(userId.toString()))
        .andExpect(jsonPath("$.accountName").value("john_doe"))
        .andExpect(jsonPath("$.roles[0].code").value("USER"))
        .andExpect(jsonPath("$.roles[0].id").value(roleId.toString()));
  }

  @Test
  @DisplayName("GET /api/v1/iam/users/{id}/roles returns role summaries")
  void getUserRoles_returnsOk() throws Exception {
    List<RoleSummaryWebResponse> summaries =
        List.of(new RoleSummaryWebResponse(roleId, "USER", "Standard User with basic privileges"));
    when(userService.getUserRoles(userId)).thenReturn(List.of(role));
    when(mapper.toRoleSummaryWebResponses(List.of(role))).thenReturn(summaries);

    mockMvc.perform(get("/api/v1/iam/users/{id}/roles", userId))
        .andDo(print())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].code").value("USER"));
  }

  @Test
  @DisplayName("GET /api/v1/iam/users/{id} returns 404 when user not found")
  void getUser_notFound_returns404() throws Exception {
    when(userService.getUserDetails(userId))
        .thenThrow(new ResourceNotFoundException("User not found"));

    mockMvc.perform(get("/api/v1/iam/users/{id}", userId))
        .andDo(print())
        .andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("POST /api/v1/iam/users creates user and returns 201")
  void createUser_returnsCreated() throws Exception {
    UUID roleId2 = UUID.randomUUID();
    CreateUserCommand command = new CreateUserCommand(
        "jane_doe", "Jane@12345", "Jane Doe", null, Set.of(roleId2), true, null);
    when(mapper.toCreateUserCommand(any(), any())).thenReturn(command);
    when(userService.createUser(command)).thenReturn(details);
    when(mapper.toUserWebResponseDto(details)).thenReturn(userDto);

    mockMvc.perform(post("/api/v1/iam/users")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"accountName\":\"jane_doe\",\"password\":\"Jane@12345\","
                + "\"displayName\":\"Jane Doe\",\"roleIds\":[\"" + roleId2 + "\"]}"))
        .andDo(print())
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.accountName").value("john_doe"));

    verify(userService).createUser(command);
  }

  @Test
  @DisplayName("POST /api/v1/iam/users returns 400 when payload invalid")
  void createUser_invalidPayload_returns400() throws Exception {
    mockMvc.perform(post("/api/v1/iam/users")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"accountName\":\"\",\"password\":\"short\"}"))
        .andDo(print())
        .andExpect(status().isBadRequest());
    verify(userService, never()).createUser(any());
  }

  @Test
  @DisplayName("PUT /api/v1/iam/users/{id} updates user and returns 200")
  void updateUser_returnsOk() throws Exception {
    UpdateUserCommand command = new UpdateUserCommand(
        userId, "New Name", "", true, null, null);
    when(mapper.toUpdateUserCommand(eq(userId), any(), any())).thenReturn(command);
    when(userService.updateUser(command)).thenReturn(details);
    when(mapper.toUserWebResponseDto(details)).thenReturn(userDto);

    mockMvc.perform(put("/api/v1/iam/users/{id}", userId)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"displayName\":\"New Name\",\"avatarUrl\":\"\"}"))
        .andDo(print())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(userId.toString()));

    verify(userService).updateUser(command);
  }

  @Test
  @DisplayName("DELETE /api/v1/iam/users/{id} soft deletes and returns 204")
  void deleteUser_ShouldExecuteCorrectDeleteTypeAndReturnNoContent() throws Exception {
    mockMvc.perform(delete("/api/v1/iam/users/{id}", userId))
        .andDo(print())
        .andExpect(status().isNoContent());

    verify(userService).softDeleteUser(eq(userId), any());
    verify(userService, never()).hardDeleteUser(any());
  }

  @Test
  @DisplayName("GET /api/v1/iam/users returns paged results with roles")
  void searchUsers_returnsOk() throws Exception {
    when(userService.searchUsers(any())).thenReturn(
        new PageImpl<>(List.of(details), PageRequest.of(0, 20), 1));
    when(mapper.toUserPageResponse(any())).thenReturn(
        new PageResponse<>(List.of(userDto), 0, 20, 1L, 1, false, false));

    mockMvc.perform(get("/api/v1/iam/users")
            .param("page", "0")
            .param("size", "20"))
        .andDo(print())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].accountName").value("john_doe"))
        .andExpect(jsonPath("$.content[0].roles[0].code").value("USER"))
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.page").value(0))
        .andExpect(jsonPath("$.size").value(20));
  }

  @Test
  @DisplayName("PATCH /api/v1/iam/users/{id}/status toggles status and returns 204")
  void toggleUserStatus_returnsNoContent() throws Exception {
    mockMvc.perform(patch("/api/v1/iam/users/{id}/status", userId)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"active\": false}"))
        .andDo(print())
        .andExpect(status().isNoContent());

    verify(userService).toggleStatus(argThat(cmd ->
        cmd.userId().equals(userId) && !cmd.active()
            && (cmd.actorId() == null || cmd.actorId().equals(userId))));
  }
}
