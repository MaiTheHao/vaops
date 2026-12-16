package c4f.vannang.vaops.modules.iam.port.mapper;

import c4f.vannang.vaops.modules.iam.internal.dto.CheckAvailableUserCommand;
import c4f.vannang.vaops.modules.iam.port.dto.CheckAvailableUserQuery;

import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface IdentityMapper {

  CheckAvailableUserCommand toInternal(CheckAvailableUserQuery query);
}
