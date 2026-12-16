package c4f.vannang.vaops.module.iam.port.mapper;

import c4f.vannang.vaops.module.iam.internal.dto.CheckAvailableUserCommand;
import c4f.vannang.vaops.module.iam.port.dto.CheckAvailableUserQuery;

import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface IdentityMapper {

  CheckAvailableUserCommand toInternal(CheckAvailableUserQuery query);
}
