package io.github.carlshg.notchs;

import org.junit.Test;
import static org.junit.Assert.*;

public class PlacementTest {
    @Test public void holePunchLinesUpAndControlsClearTheStatusBar() {
        Placement p = Placement.fit(1260,2800,0,0,120,72,630,18,98,354,30,0,0);
        assertEquals(630,p.x + p.width/2);
        assertEquals(18,p.y);
        assertEquals(120,p.y+p.headroom);
        assertEquals(2680,p.maxHeight);
    }

    @Test public void offCenterAndNarrowDisplaysKeepThePanelOnScreen() {
        Placement p = Placement.fit(320,600,18,0,28,30,29,4,36,350,10,-40,4);
        assertEquals(28,p.x); assertEquals(282,p.width);
        assertEquals(40,p.y+p.headroom);
        assertTrue(p.x+p.width <= 310);
        assertTrue(p.y+p.maxHeight <= 570);
    }

    @Test public void phonesWithoutACutoutUseTheCenterBelowTheStatusBar() {
        Placement p = Placement.fit(900,480,45,15,28,20,0,0,0,350,10,12,8);
        assertEquals(462,p.x+p.width/2);
        assertEquals(36,p.y); assertEquals(0,p.headroom);
    }
}
