package eu.isygoit.service.impl;

import eu.isygoit.exception.BadRequestException;
import eu.isygoit.model.UserDisplayPreference;
import eu.isygoit.repository.UserDisplayPreferenceRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserPreferenceServiceTest {
    private final UserDisplayPreferenceRepository repository = mock(UserDisplayPreferenceRepository.class);
    private final UserPreferenceService service = new UserPreferenceService(repository);

    @Test
    void returnsEmptyValueWhenTheUserHasNoSavedPreference() {
        when(repository.findByTenantIgnoreCaseAndUsernameIgnoreCaseAndPreferenceKey("t1", "alice",
                UserPreferenceService.SCHEDULE_GANTT)).thenReturn(Optional.empty());

        assertEquals("", service.getGanttPreferences("t1", "alice"));
    }

    @Test
    void createsThePreferenceForTheAuthenticatedUserOnly() {
        when(repository.findByTenantIgnoreCaseAndUsernameIgnoreCaseAndPreferenceKey(any(), any(), any()))
                .thenReturn(Optional.empty());

        service.saveGanttPreferences("t1", "alice", "groupBy=TEAM;density=COMPACT");

        ArgumentCaptor<UserDisplayPreference> saved = ArgumentCaptor.forClass(UserDisplayPreference.class);
        verify(repository).save(saved.capture());
        assertEquals("t1", saved.getValue().getTenant());
        assertEquals("alice", saved.getValue().getUsername());
        assertEquals(UserPreferenceService.SCHEDULE_GANTT, saved.getValue().getPreferenceKey());
        assertEquals("groupBy=TEAM;density=COMPACT", saved.getValue().getPreferenceValue());
    }

    @Test
    void updatesTheExistingPreferenceInsteadOfDuplicatingIt() {
        UserDisplayPreference existing = UserDisplayPreference.builder().tenant("t1").username("alice")
                .preferenceKey(UserPreferenceService.SCHEDULE_GANTT).preferenceValue("old=1").build();
        when(repository.findByTenantIgnoreCaseAndUsernameIgnoreCaseAndPreferenceKey("t1", "alice",
                UserPreferenceService.SCHEDULE_GANTT)).thenReturn(Optional.of(existing));

        service.saveGanttPreferences("t1", "alice", "groupBy=EMPLOYEE");

        assertEquals("groupBy=EMPLOYEE", existing.getPreferenceValue());
        verify(repository).save(existing);
    }

    @Test
    void rejectsBlankUserUnsafeCharactersAndOversizedValues() {
        assertThrows(BadRequestException.class, () -> service.saveGanttPreferences("t1", " ", "a=b"));
        assertThrows(BadRequestException.class, () -> service.saveGanttPreferences("t1", "alice", "<script>"));
        assertThrows(BadRequestException.class,
                () -> service.saveGanttPreferences("t1", "alice", "a=".concat("b".repeat(600))));
        verify(repository, never()).save(any());
    }
}
