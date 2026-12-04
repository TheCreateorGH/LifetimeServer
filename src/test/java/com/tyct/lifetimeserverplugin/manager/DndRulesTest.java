package com.tyct.lifetimeserverplugin.manager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class DndRulesTest {
    @Test
    void mentionMatchingNormalizesCaseAndPunctuationButKeepsWordBoundaries() {
        assertTrue(DndRules.matches("Hey, MARY-JANE!", "Mary Jane"));
        assertFalse(DndRules.matches("Samantha is here", "Sam"));
        assertFalse(DndRules.matches("hello", ""));
    }

    @Test
    void aliasValidationRejectsNormalizedDuplicatesAndOverlongAliases() {
        assertEquals(DndRules.AliasValidation.DUPLICATE,
                DndRules.validateAlias("Mary Jane", List.of("mary-jane")));
        assertEquals(DndRules.AliasValidation.TOO_LONG,
                DndRules.validateAlias("a".repeat(DndRules.MAX_ALIAS_LENGTH + 1), List.of()));
        assertEquals(DndRules.AliasValidation.EMPTY, DndRules.validateAlias("!!!", List.of()));
    }

    @Test
    void aliasValidationCapsTheNumberOfAliases() {
        List<String> aliases = java.util.stream.IntStream.range(0, DndRules.MAX_ALIASES)
                .mapToObj(index -> "alias" + index)
                .toList();

        assertEquals(DndRules.AliasValidation.LIMIT_REACHED,
                DndRules.validateAlias("another", aliases));
    }

    @Test
    void noticeCooldownExpiresAtItsBoundary() {
        assertTrue(DndRules.isCoolingDown(1_000L,
                1_000L + DndRules.NOTICE_COOLDOWN_NANOS - 1));
        assertFalse(DndRules.isCoolingDown(1_000L,
                1_000L + DndRules.NOTICE_COOLDOWN_NANOS));
    }
}
