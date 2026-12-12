package c4f.vannang.vaops.modules.iam.internal.mapper;

import c4f.vannang.vaops.modules.iam.internal.dto.ChangePasswordCommand;
import c4f.vannang.vaops.modules.iam.internal.dto.CheckAvailableUserCommand;
import c4f.vannang.vaops.modules.iam.internal.dto.FindByAccountNameCommand;
import c4f.vannang.vaops.modules.iam.internal.dto.FindByIdCommand;
import c4f.vannang.vaops.modules.iam.internal.dto.RecordFailedLoginCommand;
import c4f.vannang.vaops.modules.iam.internal.dto.RecordSuccessfulLoginCommand;
import c4f.vannang.vaops.modules.iam.internal.dto.RegisterUserCommand;
import c4f.vannang.vaops.modules.iam.internal.dto.SoftDeleteUserCommand;
import c4f.vannang.vaops.modules.iam.internal.dto.ToggleUserStatusCommand;
import c4f.vannang.vaops.modules.iam.internal.dto.UpdateProfileCommand;
import c4f.vannang.vaops.modules.iam.port.dto.ChangePasswordRequest;
import c4f.vannang.vaops.modules.iam.port.dto.CheckAvailableUserQuery;
import c4f.vannang.vaops.modules.iam.port.dto.FindByAccountNameQuery;
import c4f.vannang.vaops.modules.iam.port.dto.FindByIdQuery;
import c4f.vannang.vaops.modules.iam.port.dto.FindForAuthQuery;
import c4f.vannang.vaops.modules.iam.port.dto.RecordFailedLoginRequest;
import c4f.vannang.vaops.modules.iam.port.dto.RecordSuccessfulLoginRequest;
import c4f.vannang.vaops.modules.iam.port.dto.RegisterRequest;
import c4f.vannang.vaops.modules.iam.port.dto.SoftDeleteUserRequest;
import c4f.vannang.vaops.modules.iam.port.dto.ToggleUserStatusRequest;
import c4f.vannang.vaops.modules.iam.port.dto.UpdateProfileRequest;

import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface IdentityMapper {

  RegisterUserCommand toInternal(RegisterRequest dto);

  FindByIdCommand toInternal(FindByIdQuery query);

  FindByAccountNameCommand toInternal(FindByAccountNameQuery query);

  FindByAccountNameCommand toInternal(FindForAuthQuery query);

  CheckAvailableUserCommand toInternal(CheckAvailableUserQuery query);

  RecordFailedLoginCommand toInternal(RecordFailedLoginRequest command);

  RecordSuccessfulLoginCommand toInternal(RecordSuccessfulLoginRequest command);

  SoftDeleteUserCommand toInternal(SoftDeleteUserRequest command);

  ToggleUserStatusCommand toInternal(ToggleUserStatusRequest command);

  UpdateProfileCommand toInternal(UpdateProfileRequest command);

  ChangePasswordCommand toInternal(ChangePasswordRequest command);
}
