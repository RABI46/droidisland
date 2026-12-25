package com.droidisland.app.assistant;
import org.junit.Test;
import static org.junit.Assert.*;
public class AssistantCommandTest {
    @Test public void timerUsesBoundedMinutes() {
        assertEquals(AssistantCommand.Kind.TIMER, AssistantCommand.parse("Lance un minuteur de 5 minutes").kind);
        assertEquals(300000L, AssistantCommand.parse("Lance un minuteur de 5 minutes").number);
        assertEquals(AssistantCommand.Kind.UNKNOWN, AssistantCommand.parse("minuteur 1441 minutes").kind);
        assertEquals(AssistantCommand.Kind.UNKNOWN, AssistantCommand.parse("minuteur 0 minutes").kind);
    }
    @Test public void freeFormDoesNotExecute() {
        assertEquals(AssistantCommand.Kind.UNKNOWN, AssistantCommand.parse("ne lance pas un minuteur de 5 minutes").kind);
        assertEquals(AssistantCommand.Kind.UNKNOWN, AssistantCommand.parse("minuteur 5 minutes et ouvre Chrome").kind);
        assertEquals(AssistantCommand.Kind.UNKNOWN, AssistantCommand.parse("rm -rf /").kind);
        assertEquals(AssistantCommand.Kind.UNKNOWN, AssistantCommand.parse(null).kind);
    }
    @Test public void commandsAreExplicitAndAccentsWork() {
        assertEquals(AssistantCommand.Kind.STOPWATCH_START, AssistantCommand.parse("Démarre le chrono").kind);
        assertEquals(AssistantCommand.Kind.MEDIA_NEXT, AssistantCommand.parse("morceau suivant").kind);
        assertEquals(AssistantCommand.Kind.BRIGHTNESS, AssistantCommand.parse("luminosité 40%").kind);
        assertEquals(AssistantCommand.Kind.UNKNOWN, AssistantCommand.parse("luminosité 101%").kind);
        assertEquals("Chrome", AssistantCommand.parse("ouvre Chrome").text);
    }
    @Test public void timerPauseAndResumeAreDifferentCommands() {
        assertEquals("TIMER_PAUSE", AssistantCommand.parse("pause minuteur").kind.name());
        assertEquals("TIMER_RESUME", AssistantCommand.parse("reprends le minuteur").kind.name());
    }
    @Test public void notesAndDraftsKeepOriginalTextAndRequireConfirmation() {
        AssistantCommand c=AssistantCommand.parse("note : Rendez-vous à 14 h");
        assertEquals(AssistantCommand.Kind.NOTE, c.kind);
        assertEquals("Rendez-vous à 14 h",c.text);
        assertTrue(c.requiresConfirmation());
        AssistantCommand m=AssistantCommand.parse("message : Bonjour !");
        assertEquals(AssistantCommand.Kind.DRAFT, m.kind);
        assertTrue(m.requiresConfirmation());
        assertEquals("Bonjour !",m.text);
    }
    @Test public void assistantNeverInventsAPaymentOrSystemCommand() {
        assertEquals(AssistantCommand.Kind.UNKNOWN, AssistantCommand.parse("achète un téléphone").kind);
        assertEquals(AssistantCommand.Kind.UNKNOWN, AssistantCommand.parse("supprime tous les fichiers").kind);
        assertEquals(AssistantCommand.Kind.UNKNOWN, AssistantCommand.parse("ouvre").kind);
    }
}
