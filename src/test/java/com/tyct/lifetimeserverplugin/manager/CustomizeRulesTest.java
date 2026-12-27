package com.tyct.lifetimeserverplugin.manager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CustomizeRulesTest {
    @Test
    void parsesEveryDocumentedColorKey() {
        for (String key : NameColors.keys()) {
            assertEquals(key, NameColors.parse(key).key());
        }
    }

    @Test
    void parsesAliasesAndNormalizedInput() {
        assertEquals("gold", NameColors.parse("orange").key());
        assertEquals("light_purple", NameColors.parse("Purple").key());
        assertEquals("dark_blue", NameColors.parse("dark blue").key());
        assertEquals("dark_gray", NameColors.parse("dark-gray").key());
        assertNull(NameColors.parse("not-a-color"));
    }

    @Test
    void validatesNicknames() {
        assertTrue(NameRules.isValid("Big Name"));
        assertTrue(NameRules.isValid("  padded  "));
        assertFalse(NameRules.isValid(""));
        assertFalse(NameRules.isValid("   "));
        assertFalse(NameRules.isValid("a".repeat(NameRules.MAX_LENGTH + 1)));
    }

    @Test
    void validatesGroupNames() {
        assertTrue(GroupNameRules.isValid("Friends_1"));
        assertTrue(GroupNameRules.isValid("A"));
        assertFalse(GroupNameRules.isValid(""));
        assertFalse(GroupNameRules.isValid("Bad Name"));
        assertFalse(GroupNameRules.isValid("bad.name"));
        assertFalse(GroupNameRules.isValid("a".repeat(GroupNameRules.MAX_LENGTH + 1)));
    }

    @Test
    void formatsTabNamesWithAndWithoutGroupPrefix() {
        assertEquals("&fNotch", TabNames.format(null, "&f", "Notch"));
        assertEquals("&d[VC] &9Notch", TabNames.format("VC", "&9", "Notch"));
    }
}