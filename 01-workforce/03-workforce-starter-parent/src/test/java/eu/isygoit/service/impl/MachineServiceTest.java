package eu.isygoit.service.impl;

import eu.isygoit.exception.BadRequestException;
import eu.isygoit.model.Machine;
import eu.isygoit.model.Site;
import eu.isygoit.repository.SiteRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MachineServiceTest {

    @Test
    void rejectsMachineWithoutSite() {
        MachineService service = new MachineService(mock(SiteRepository.class));

        assertThrows(BadRequestException.class, () -> service.create("tenant-a", Machine.builder().build()));
    }

    @Test
    void rejectsMachineFromUnavailableSite() {
        SiteRepository sites = mock(SiteRepository.class);
        MachineService service = new MachineService(sites);
        when(sites.findByTenantIgnoreCaseAndId("tenant-a", 7L)).thenReturn(Optional.of(
                Site.builder().id(7L).active(false).build()));
        Machine machine = Machine.builder().site(Site.builder().id(7L).build()).build();

        assertThrows(BadRequestException.class, () -> service.create("tenant-a", machine));
    }
}
