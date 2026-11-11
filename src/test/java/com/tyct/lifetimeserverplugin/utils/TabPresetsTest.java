package com.tyct.lifetimeserverplugin.utils;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TabPresetsTest {
    @Test
    void filtersLiteralOptionsCaseInsensitively() {
        assertEquals(List.of("help"), TabPresets.options("HE", "help", "reload"));
    }

    @Test
    void preservesMatchingOptionOrder() {
        assertEquals(List.of("add", "admin"), TabPresets.matching("a", List.of("add", "admin")));
    }

    @Test
    void treatsNullInputAsEmptyPrefix() {
        assertEquals(List.of("one", "two"), TabPresets.matching(null, List.of("one", "two")));
    }
}
