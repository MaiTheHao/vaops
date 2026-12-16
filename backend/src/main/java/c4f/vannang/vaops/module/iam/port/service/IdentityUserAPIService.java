package c4f.vannang.vaops.module.iam.port.service;

import c4f.vannang.vaops.module.iam.port.dto.CheckAvailableUserQuery;

public interface IdentityUserAPIService {

  void checkAvailableUser(CheckAvailableUserQuery query);
}
