package eu.isygoit.mapper;

import eu.isygoit.dto.data.EmployeeDto;
import eu.isygoit.dto.data.EmployeeTeamMembershipDto;
import eu.isygoit.model.EmployeeTeamMembership;
import eu.isygoit.model.Employee;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.NullValueCheckStrategy;

/**
 * Mapper for {@link Employee} ↔ {@link EmployeeDto}.
 * <p>
 * Mirrors {@link InstitutionMapper} for consistency across the workforce domain.
 * <p>
 * Nested references are mapped automatically by MapStruct using:
 * <ul>
 *     <li>{@link EmployeeParentLinkMapper} — for {@code parents};</li>
 *     <li>{@link SchoolLevelMapper} — for {@code levels};</li>
 *     <li>{@link SchoolClassMapper} — for {@code classes};</li>
 *     <li>{@link EmployeeLinkedFileMapper} — for {@code additionalFiles}.</li>
 * </ul>
 */
@Mapper(nullValueCheckStrategy = NullValueCheckStrategy.ALWAYS, componentModel = "spring",
        uses = {EmployeeLinkedFileMapper.class, SiteMapper.class, SkillMapper.class, QualificationMapper.class})
public interface EmployeeMapper extends EntityMapper<Employee, EmployeeDto> {

    @Mapping(target = "teamId", source = "team.id")
    @Mapping(target = "teamCode", source = "team.code")
    @Mapping(target = "teamName", source = "team.name")
    EmployeeTeamMembershipDto teamMembershipToDto(EmployeeTeamMembership membership);

    @Mapping(target = "team.id", source = "teamId")
    EmployeeTeamMembership teamMembershipToEntity(EmployeeTeamMembershipDto membership);
}