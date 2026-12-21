package eu.isygoit.mapper;

import eu.isygoit.dto.data.ProjectDto;
import eu.isygoit.model.Project;
import org.mapstruct.Mapper;
import org.mapstruct.NullValueCheckStrategy;

@Mapper(
        nullValueCheckStrategy = NullValueCheckStrategy.ALWAYS,
        componentModel = "spring"
)
public interface ProjectMapper extends EntityMapper<Project, ProjectDto> {
}
