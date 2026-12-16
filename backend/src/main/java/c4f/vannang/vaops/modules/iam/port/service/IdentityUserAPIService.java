package c4f.vannang.vaops.modules.iam.port.service;

import c4f.vannang.vaops.modules.iam.port.dto.CheckAvailableUserQuery;

public interface IdentityUserAPIService {

  void checkAvailableUser(CheckAvailableUserQuery query);
}
