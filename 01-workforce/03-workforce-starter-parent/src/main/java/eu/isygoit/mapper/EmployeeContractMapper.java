package eu.isygoit.mapper;

import eu.isygoit.dto.data.EmployeeContractDto;
import eu.isygoit.model.EmployeeContract;
import org.mapstruct.Mapper;
import org.mapstruct.NullValueCheckStrategy;

@Mapper(nullValueCheckStrategy = NullValueCheckStrategy.ALWAYS, componentModel = "spring",
        uses = {EmployeeMinMapper.class, RuleSetMapper.class})
public interface EmployeeContractMapper extends EntityMapper<EmployeeContract, EmployeeContractDto> {
}
