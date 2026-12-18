package eu.isygoit.repository;

import eu.isygoit.model.UserDisplayPreference;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAssignableRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserDisplayPreferenceRepository
        extends JpaPagingAndSortingTenantAssignableRepository<UserDisplayPreference, Long> {
    Optional<UserDisplayPreference> findByTenantIgnoreCaseAndUsernameIgnoreCaseAndPreferenceKey(
            String tenant, String username, String preferenceKey);
}
