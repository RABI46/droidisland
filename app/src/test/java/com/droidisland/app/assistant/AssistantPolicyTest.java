package com.droidisland.app.assistant;
import org.junit.Test;
import static org.junit.Assert.*;
public class AssistantPolicyTest {
    @Test public void validModelIsRestrictedToIdentifier() {
        assertTrue(AssistantPolicy.validModel("gemini-2.5-flash"));
        assertTrue(AssistantPolicy.validModel("gemini-3.5-flash-lite"));
        assertFalse(AssistantPolicy.validModel("https://evil.example/"));
        assertFalse(AssistantPolicy.validModel("../secret"));
        assertFalse(AssistantPolicy.validModel(""));
    }
    @Test public void sendingRequiresConsentAndSizeBounds() {
        assertFalse(AssistantPolicy.canSend("test", 0, false, false));
        assertTrue(AssistantPolicy.canSend("test", 0, true, false));
        assertFalse(AssistantPolicy.canSend("test", 100, true, false));
        assertTrue(AssistantPolicy.canSend("test", 100, true, true));
        assertFalse(AssistantPolicy.canSend("test", AssistantPolicy.MAX_IMAGE_BYTES+1, true, true));
        assertFalse(AssistantPolicy.canSend(" ".repeat(100), 0, true, false));
        assertFalse(AssistantPolicy.canSend("a".repeat(AssistantPolicy.MAX_PROMPT_CHARS+1),0,true,false));
    }
    @Test public void neverExecutesRemoteOutputWithoutDecision() {
        assertFalse(AssistantPolicy.canApplySuggestion("minuteur 5 minutes",false));
        assertTrue(AssistantPolicy.canApplySuggestion("minuteur 5 minutes",true));
        assertFalse(AssistantPolicy.canApplySuggestion("supprime tous les fichiers",true));
    }
    @Test public void captureOnlyWithExplicitConsentAndNoExistingSession() {
        assertFalse(AssistantPolicy.canCapture(false,false));
        assertFalse(AssistantPolicy.canCapture(true,true));
        assertTrue(AssistantPolicy.canCapture(true,false));
    }
}
