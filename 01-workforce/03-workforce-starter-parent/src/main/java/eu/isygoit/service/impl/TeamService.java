package eu.isygoit.service.impl;

import eu.isygoit.annotation.InjectCodeGen;
import eu.isygoit.annotation.InjectRepository;
import eu.isygoit.com.rest.service.tenancy.CodeAssignableTenantService;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.exception.ObjectNotFoundException;
import eu.isygoit.model.AppNextCode;
import eu.isygoit.model.Employee;
import eu.isygoit.model.Site;
import eu.isygoit.model.Team;
import eu.isygoit.model.TeamMembership;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.repository.EmployeeRepository;
import eu.isygoit.repository.ScheduleRepository;
import eu.isygoit.repository.SiteRepository;
import eu.isygoit.repository.TeamRepository;
import eu.isygoit.service.ITeamService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Slf4j
@Service
@Transactional
@InjectRepository(value = TeamRepository.class)
@InjectCodeGen(value = NextCodeService.class)
public class TeamService extends CodeAssignableTenantService<Long, Team, TeamRepository>
        implements ITeamService {

    private final SiteRepository siteRepository;
    private final EmployeeRepository employeeRepository;
    private final TeamRepository teamRepository;

    public TeamService(SiteRepository siteRepository,
                      EmployeeRepository employeeRepository,
                      TeamRepository teamRepository) {
        this.siteRepository = siteRepository;
        this.employeeRepository = employeeRepository;
        this.teamRepository = teamRepository;
    }

    @Override
    public Team create(String tenant, Team team) {
        if (team != null) {
            team.setId(null);
        }
        prepareReferences(tenant, team, null);
        return super.create(tenant, team);
    }

    @Override
    public Team update(String tenant, Team team) {
        Team original = teamRepository.findByTenantIgnoreCaseAndId(tenant, team.getId())
                .orElseThrow(() -> new ObjectNotFoundException("Team not found with id: " + team.getId()));
        prepareReferences(tenant, team, original.getSite());
        team.setMembers(mergeMembershipHistory(original.getMembers(), team.getMembers()));
        return super.update(tenant, team);
    }

    private List<TeamMembership> mergeMembershipHistory(List<TeamMembership> original,
                                                        List<TeamMembership> requested) {
        List<TeamMembership> merged = new ArrayList<>();
        List<TeamMembership> desired = requested == null ? List.of() : requested;
        for (TeamMembership old : original == null ? List.<TeamMembership>of() : original) {
            TeamMembership replacement = desired.stream()
                    .filter(value -> sameMembershipKey(old, value))
                    .findFirst()
                    .orElse(null);
            if (replacement != null) {
                merged.add(replacement);
            } else {
                if (old.getStartDate().isAfter(LocalDate.now())) {
                    continue;
                }
                LocalDate endDate = old.getEndDate();
                if (endDate == null || !endDate.isBefore(LocalDate.now())) {
                    endDate = LocalDate.now();
                }
                merged.add(TeamMembership.builder()
                        .employee(old.getEmployee())
                        .startDate(old.getStartDate())
                        .endDate(endDate)
                        .build());
            }
        }
        for (TeamMembership value : desired) {
            if (original == null || original.stream().noneMatch(old -> sameMembershipKey(old, value))) {
                merged.add(value);
            }
        }
        return merged;
    }

    private boolean sameMembershipKey(TeamMembership left, TeamMembership right) {
        return left.getEmployee() != null && right.getEmployee() != null
                && Objects.equals(left.getEmployee().getId(), right.getEmployee().getId())
                && Objects.equals(left.getStartDate(), right.getStartDate());
    }

    private void prepareReferences(String tenant, Team team, Site existingSite) {
        if (team == null || team.getSite() == null || team.getSite().getId() == null) {
            throw new BadRequestException("A site is required for the team.");
        }
        Site site = siteRepository.findByTenantIgnoreCaseAndId(tenant, team.getSite().getId())
                .filter(value -> Boolean.TRUE.equals(value.getActive())
                        || (existingSite != null && Objects.equals(existingSite.getId(), value.getId())))
                .orElseThrow(() -> new BadRequestException("The selected site is unavailable for this tenant."));
        team.setSite(site);

        if (team.getManager() != null) {
            team.setManager(findEmployee(tenant, team.getManager()));
        }

        List<TeamMembership> memberships = new ArrayList<>();
        if (team.getMembers() != null) {
            for (TeamMembership member : team.getMembers()) {
                if (member == null || member.getStartDate() == null
                        || (member.getEndDate() != null && member.getEndDate().isBefore(member.getStartDate()))) {
                    throw new BadRequestException("Each team member needs a valid membership date range.");
                }
                member.setEmployee(findEmployee(tenant, member.getEmployee()));
                memberships.add(member);
            }
        }
        team.setMembers(memberships);
    }

    private Employee findEmployee(String tenant, Employee requested) {
        if (requested == null || requested.getId() == null) {
            throw new BadRequestException("Each team employee reference must include an id.");
        }
        return employeeRepository.findByTenantIgnoreCaseAndId(tenant, requested.getId())
                .orElseThrow(() -> new BadRequestException("A selected employee is unavailable for this tenant."));
    }

    @Override
    public AppNextCode initCodeGenerator() {
        return AppNextCode.builder()
                .tenant(TenantConstants.SUPER_TENANT_NAME)
                .entity(Team.class.getSimpleName())
                .attribute(SchemaColumnConstantName.C_CODE)
                .prefix("TEM")
                .valueLength(6L)
                .codeValue(1L)
                .increment(1)
                .build();
    }

    @Override
    public void delete(String tenant, Long id) {
        Team team = findById(tenant, id)
                .orElseThrow(() -> new ObjectNotFoundException("Team not found with id: " + id));
        if (Boolean.TRUE.equals(team.getActive())) {
            team.setActive(false);
            super.update(tenant, team);
            log.info("Deactivated team {} for tenant {}", id, tenant);
        }
    }

    @Override
    public void deleteBatch(String tenant, List<Team> teams) {
        for (Team team : teams) {
            delete(tenant, team.getId());
        }
    }

    /* The generic batch operations bypass create/update: route each item through them. */
    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<Team> createBatch(String tenant, java.util.List<Team> objects) {
        return objects.stream().map(object -> create(tenant, object)).toList();
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<Team> updateBatch(String tenant, java.util.List<Team> objects) {
        return objects.stream().map(object -> update(tenant, object)).toList();
    }
}
