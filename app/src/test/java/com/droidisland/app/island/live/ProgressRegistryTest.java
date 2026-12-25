package com.droidisland.app.island.live;

import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;
import static org.junit.Assert.*;

public class ProgressRegistryTest {
    @Test public void tracksConcurrentRouteDownloadAndDeliveryWithoutOverwrite() {
        var registry = new ProgressRegistry<String>(16, item -> item.split(":")[0], item -> item.startsWith("route:"));
        registry.put("route:Maps");
        registry.put("download:30%");
        registry.put("parcel:in transit");
        assertEquals(Arrays.asList("parcel:in transit", "download:30%", "route:Maps"), registry.snapshot(false));
        assertEquals(Arrays.asList("route:Maps", "parcel:in transit", "download:30%"), registry.snapshot(true));
        registry.put("download:60%");
        assertEquals(Arrays.asList("download:60%", "parcel:in transit", "route:Maps"), registry.snapshot(false));
        assertTrue(registry.remove("download"));
        assertEquals(Arrays.asList("parcel:in transit", "route:Maps"), registry.snapshot(false));
        registry.clear();
        assertEquals(Collections.emptyList(), registry.snapshot(false));
    }

    @Test public void boundsMemoryAndOnlyClearsRejectedEntries() {
        var registry = new ProgressRegistry<String>(2, item -> item.split(":")[0], item -> false);
        registry.put("a:1");
        registry.put("b:1");
        registry.put("c:1");
        assertEquals(Arrays.asList("c:1", "b:1"), registry.snapshot(false));
        registry.removeIf(item -> item.startsWith("b:"));
        assertEquals(Collections.singletonList("c:1"), registry.snapshot(false));
    }
}
