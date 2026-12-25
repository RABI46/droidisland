package com.droidisland.app.assistant;
import org.junit.Test;
import static org.junit.Assert.*;
import java.nio.file.*;
public class AssistantIntegrationContractTest {
    private static String source(String path) throws Exception {
        Path p=Paths.get("src/main",path);
        if(!Files.exists(p))p=Paths.get("app/src/main",path);
        return new String(Files.readAllBytes(p), java.nio.charset.StandardCharsets.UTF_8);
    }
    @Test public void assistantComponentsArePrivateAndSpeechIsExplicit() throws Exception {
        String manifest=source("AndroidManifest.xml");
        assertTrue(manifest.contains("android:name=\".assistant.AssistantActivity\""));
        assertTrue(manifest.contains("android:name=\".assistant.AssistantCaptureService\""));
        assertTrue(manifest.contains("android.permission.RECORD_AUDIO"));
        assertFalse(manifest.contains("android.permission.FOREGROUND_SERVICE_MICROPHONE"));
        String access=source("res/xml/accessibility_service_config.xml");
        assertTrue(access.contains("android:canRetrieveWindowContent=\"false\""));
    }
    @Test public void islandHonoursAssistantVisibilityAndReportsOnlyWorkState() throws Exception {
        String island=source("java/com/droidisland/app/island/IslandView.kt");
        assertTrue(island.contains("QuickTool.ASSISTANT.name !in quickToolLayout.hidden"));
        String labels=source("java/com/droidisland/app/island/quicktools/QuickToolActivityPanel.kt");
        assertTrue(labels.contains("QuickTool.ASSISTANT -> if (status.assistantBusy)"));
    }
    @Test public void assistantHasQuickToolAndIslandEntry() throws Exception {
        String tool=source("java/com/droidisland/app/island/quicktools/QuickToolsActivity.kt");
        assertTrue(tool.contains("ASSISTANT(R.string.quick_tools_assistant)"));
        String island=source("java/com/droidisland/app/island/IslandView.kt");
        assertTrue(island.contains("AssistantActivity.open(context)"));
    }
}
