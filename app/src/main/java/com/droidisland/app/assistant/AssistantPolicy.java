package com.droidisland.app.assistant;

/** Deterministic limits and consent gates shared by the UI and transport. */
public final class AssistantPolicy {
    private AssistantPolicy() {}
    public static final int MAX_PROMPT_CHARS=4000;
    public static final int MAX_IMAGE_BYTES=2_000_000;
    public static boolean validModel(String model) {
        return model!=null && model.matches("gemini-[a-zA-Z0-9][a-zA-Z0-9._-]{0,80}");
    }
    public static boolean canSend(String prompt,int bytes,boolean confirmed,boolean imageConfirmed) {
        return confirmed&&prompt!=null&&!prompt.trim().isEmpty()&&prompt.length()<=MAX_PROMPT_CHARS
            &&bytes>=0&&bytes<=MAX_IMAGE_BYTES&&(bytes==0||imageConfirmed);
    }
    public static boolean canApplySuggestion(String text,boolean confirmed) {
        return confirmed&&AssistantCommand.parse(text).kind!=AssistantCommand.Kind.UNKNOWN;
    }
    public static boolean canCapture(boolean consent,boolean sessionActive) {return consent&&!sessionActive;}
}
