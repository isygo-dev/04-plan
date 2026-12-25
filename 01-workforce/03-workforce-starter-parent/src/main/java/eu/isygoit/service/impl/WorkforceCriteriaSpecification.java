package eu.isygoit.service.impl;

import eu.isygoit.enums.IEnumCriteriaCombiner;
import eu.isygoit.filter.QueryCriteria;
import eu.isygoit.helper.CriteriaHelper;
import eu.isygoit.model.IIdAssignable;
import org.springframework.data.jpa.domain.Specification;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

final class WorkforceCriteriaSpecification {

    private WorkforceCriteriaSpecification() {
    }

    static <T extends IIdAssignable> Specification<T> build(String tenant, String criteria, Class<T> entityType) {
        List<QueryCriteria> parsed = CriteriaHelper.convertSqlWhereToCriteria(criteria);
        Set<String> annotatedFields = CriteriaHelper.getCriteriaData(entityType).stream()
                .map(eu.isygoit.dto.common.CriteriaFieldDto::name)
                .collect(Collectors.toSet());
        List<QueryCriteria> scalarCriteria = new ArrayList<>();
        List<QueryCriteria> enumCriteria = new ArrayList<>();
        for (QueryCriteria criterion : parsed) {
            if (annotatedFields.contains(criterion.getName())
                    && fieldType(entityType, criterion.getName()).isEnum()) {
                enumCriteria.add(criterion);
            } else {
                scalarCriteria.add(criterion);
            }
        }

        Specification<T> specification = CriteriaHelper.buildSpecification(tenant, scalarCriteria, entityType);
        if (enumCriteria.isEmpty()) {
            return specification;
        }
        return specification.and((root, query, builder) -> {
            jakarta.persistence.criteria.Predicate combined = null;
            for (QueryCriteria criterion : enumCriteria) {
                Enum<?> value = enumValue(fieldType(entityType, criterion.getName()), criterion.getValue());
                jakarta.persistence.criteria.Predicate predicate = switch (criterion.getOperator()) {
                    case EQ -> builder.equal(root.get(criterion.getName()), value);
                    case NE -> builder.notEqual(root.get(criterion.getName()), value);
                    default -> throw new IllegalArgumentException(
                            "Only equality operators are supported for enum criteria.");
                };
                if (combined == null) {
                    combined = predicate;
                } else if (criterion.getCombiner() == IEnumCriteriaCombiner.Types.AND) {
                    combined = builder.and(combined, predicate);
                } else {
                    combined = builder.or(combined, predicate);
                }
            }
            return combined;
        });
    }

    private static Class<?> fieldType(Class<?> entityType, String fieldName) {
        Class<?> current = entityType;
        while (current != null && current != Object.class) {
            try {
                Field field = current.getDeclaredField(fieldName);
                return field.getType();
            } catch (NoSuchFieldException ignored) {
                current = current.getSuperclass();
            }
        }
        throw new IllegalArgumentException("Unknown criteria field: " + fieldName);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static Enum<?> enumValue(Class<?> enumType, String value) {
        if (!enumType.isEnum()) {
            throw new IllegalArgumentException("Criteria field is not an enum.");
        }
        return Enum.valueOf((Class) enumType, value);
    }
}
