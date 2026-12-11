package eu.isygoit.service.impl;

import eu.isygoit.exception.BadRequestException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RuleSetServiceTest {

    @Test
    void incrementsRuleSetVersion() {
        assertEquals(5, RuleSetService.nextVersion(4));
    }

    @Test
    void rejectsInvalidRuleSetVersion() {
        assertThrows(BadRequestException.class, () -> RuleSetService.nextVersion(null));
        assertThrows(BadRequestException.class, () -> RuleSetService.nextVersion(Integer.MAX_VALUE));
    }
}
