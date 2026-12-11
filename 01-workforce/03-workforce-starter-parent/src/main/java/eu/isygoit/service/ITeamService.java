package eu.isygoit.service;

import eu.isygoit.com.rest.service.tenancy.ICrudTenantServiceOperations;
import eu.isygoit.model.Team;

public interface ITeamService extends ICrudTenantServiceOperations<Long, Team> {
}
