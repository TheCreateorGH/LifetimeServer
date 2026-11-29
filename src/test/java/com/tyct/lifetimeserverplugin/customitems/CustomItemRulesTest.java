package com.tyct.lifetimeserverplugin.customitems;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;

class CustomItemRulesTest {
    @Test
    void sniperDamageHasMinimumAndPlayerHealthFloor() {
        assertEquals(1.0, CustomItemRules.sniperDamage(1.0, 0.25));
        assertEquals(5.0, CustomItemRules.sniperDamage(20.0, 0.25));
        assertEquals(0.5, CustomItemRules.playerRemainingHealth(1.0, 3.0));
        assertEquals(7.0, CustomItemRules.playerRemainingHealth(10.0, 3.0));
    }

    @Test
    void waystoneCostUsesDistanceLimitsAndCrossDimensionFee() {
        assertEquals(5, CustomItemRules.waystoneCost(100.0, false, 25, 5, 40, 10));
        assertEquals(15, CustomItemRules.waystoneCost(100.0, true, 25, 5, 40, 10));
        assertEquals(40, CustomItemRules.waystoneCost(1000.0, false, 25, 5, 40, 10));
    }

}
