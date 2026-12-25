package com.droidisland.app.assistant;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Only complete, explicitly named local commands are accepted. No dynamic code or shell. */
public final class AssistantCommand {
    public enum Kind {
        UNKNOWN, HELP, TIMER, TIMER_STOP, TIMER_PAUSE, TIMER_RESUME, STOPWATCH_START, STOPWATCH_PAUSE,
        STOPWATCH_RESET, POMODORO, MEDIA_PLAY, MEDIA_PAUSE, MEDIA_NEXT, MEDIA_PREVIOUS,
        BRIGHTNESS, OPEN_APP, NOTE, NOTES, FILES, AGENDA, CALENDAR_ADD, DRAFT
    }
    public final Kind kind;
    public final long number;
    public final String text;
    private AssistantCommand(Kind kind, long number, String text) {
        this.kind=kind; this.number=number; this.text=text;
    }
    private static AssistantCommand of(Kind k) { return new AssistantCommand(k,0,""); }
    private static AssistantCommand value(Kind k,long n) { return new AssistantCommand(k,n,""); }
    private static AssistantCommand content(Kind k,String s) {
        String v=s.trim();
        return v.isEmpty() || v.length()>1000 || v.chars().anyMatch(c -> c<32 && c!='\n') ? of(Kind.UNKNOWN) : new AssistantCommand(k,0,v);
    }
    public static String normalize(String s) {
        if(s==null)return "";
        return Normalizer.normalize(s,Normalizer.Form.NFD).replaceAll("\\p{M}","")
            .toLowerCase(Locale.ROOT).replaceAll("\\s+"," ").trim();
    }
    public static AssistantCommand parse(String input) {
        if(input==null||input.length()>1200)return of(Kind.UNKNOWN);
        String original=input.trim(), s=normalize(original);
        Matcher m=Pattern.compile("^(?:(?:lance|demarre|mets) (?:un |le )?)?minuteur (?:de )?(\\d{1,5}) (minutes?|min|secondes?|s)$").matcher(s);
        if(m.matches()) {
            long n=Long.parseLong(m.group(1)), ms=n*(m.group(2).startsWith("s")?1000:60000);
            return ms>0&&ms<=86_400_000?value(Kind.TIMER,ms):of(Kind.UNKNOWN);
        }
        m=Pattern.compile("^(?:regle (?:la )?)?luminosite (?:a )?(\\d{1,3}) ?%?$").matcher(s);
        if(m.matches()) { int n=Integer.parseInt(m.group(1));return n<=100?value(Kind.BRIGHTNESS,n):of(Kind.UNKNOWN); }
        m=Pattern.compile("^(?:ouvre|ouvrir)\\s+(.+)$",Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE).matcher(original);
        if(m.matches())return content(Kind.OPEN_APP,m.group(1));
        m=Pattern.compile("^(note|message|evenement|événement)\\s*:\\s*(.+)$",Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE|Pattern.DOTALL).matcher(original);
        if(m.matches())return content(s.startsWith("note")?Kind.NOTE:s.startsWith("message")?Kind.DRAFT:Kind.CALENDAR_ADD,m.group(2));
        return switch(s) {
            case "aide","commandes","que peux-tu faire","que peux tu faire" -> of(Kind.HELP);
            case "arrete le minuteur","stop minuteur" -> of(Kind.TIMER_STOP);
            case "pause minuteur","pause le minuteur" -> of(Kind.TIMER_PAUSE);
            case "reprends le minuteur","reprends minuteur" -> of(Kind.TIMER_RESUME);
            case "demarre le chrono","lance le chrono","chrono","chronometre" -> of(Kind.STOPWATCH_START);
            case "pause chrono","pause le chrono" -> of(Kind.STOPWATCH_PAUSE);
            case "remets le chrono a zero","reset chrono" -> of(Kind.STOPWATCH_RESET);
            case "pomodoro","lance pomodoro","lance un pomodoro" -> of(Kind.POMODORO);
            case "joue la musique","reprends la musique","lecture" -> of(Kind.MEDIA_PLAY);
            case "pause musique","pause la musique","arrete la musique" -> of(Kind.MEDIA_PAUSE);
            case "morceau suivant","musique suivante" -> of(Kind.MEDIA_NEXT);
            case "morceau precedent","musique precedente" -> of(Kind.MEDIA_PREVIOUS);
            case "notes","mes notes" -> of(Kind.NOTES);
            case "fichiers","mes fichiers" -> of(Kind.FILES);
            case "agenda","mon agenda","calendrier" -> of(Kind.AGENDA);
            default -> of(Kind.UNKNOWN);
        };
    }
    public boolean requiresConfirmation() {
        return switch(kind) {
            case NOTE, BRIGHTNESS, CALENDAR_ADD, DRAFT -> true;
            default -> false;
        };
    }
}
