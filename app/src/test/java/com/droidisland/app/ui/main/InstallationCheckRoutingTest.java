package com.droidisland.app.ui.main;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.junit.Test;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class InstallationCheckRoutingTest {
    @Test
    public void installationCheckNeverPostsToAndroid() throws Exception {
        Path source = Paths.get("src/main/java/com/droidisland/app/ui/main/InstallationCheckCard.kt");
        if (!Files.isRegularFile(source)) source = Paths.get("app").resolve(source);
        String code = new String(Files.readAllBytes(source), StandardCharsets.UTF_8);
        assertFalse("The installation check posts a notification to the Android tray", code.contains(".notify("));
        assertTrue("The installation check must route directly to the running overlay", code.contains("IslandOverlayService.showInstallationPreview("));
    }
}
