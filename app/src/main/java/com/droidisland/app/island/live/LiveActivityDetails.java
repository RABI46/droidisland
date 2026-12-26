package com.droidisland.app.island.live;

import java.text.Normalizer;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Only interprets fields already present in an Android notification. No tracking, location or network API. */
public final class LiveActivityDetails {
    public enum Kind { NAVIGATION, DELIVERY, DOWNLOAD, TRANSFER }

    private static final Pattern DISTANCE = Pattern.compile("(?iu)(?<![\\p{L}\\p{N}])\\d+(?:[.,]\\d+)?[ \\u00a0\\u202f]*(?:km|m|mi|ft)(?![\\p{L}\\p{N}])");
    private static final Pattern ARRIVAL = Pattern.compile("(?iu)(?:\\bETA\\b|arrivée|arrivee|arrival|arriving at|arrive at)(?:\\s+(?:prévue|prevue|estimée|estimee|estimat(?:ed|ion)))?\\s*[:à]?\\s*(?:\\d{1,2}\\s*[:h]\\s*\\d{2}(?:\\s*[ap]m)?|\\d{1,2}\\s*[ap]m)(?!\\d)");
    private static final Pattern DELIVERY_SOURCE = Pattern.compile("(?:^|\\.)(?:dhl|ups|fedex|laposte|chronopost|mondialrelay|inpost|dpd|gls|aftership|colissimo|colisprive|amazon)(?:\\.|$)");
    private static final Pattern PARCEL_WORDS = Pattern.compile("\\b(?:colis|envoi|commande|livraison|parcel|shipment|package|order|delivery|tracking|expedition)\\b");
    private static final Pattern PARCEL_STATUS = Pattern.compile("\\b(?:en transit|en cours de livraison|en livraison|livr(?:e|ee|es|ees)|expedi(?:e|ee|es|ees)|arriv(?:e|ee) (?:au|dans|en)|disponible (?:au|en)|a retirer|pris en charge|retard(?:e|ee)?|out for delivery|delivered|shipped|in transit|ready for pickup|available for pickup|attempted delivery|delivery attempted|exception de livraison)\\b");
    private static final Pattern DOWNLOAD_WORDS = Pattern.compile("\\b(?:telechargement|telecharger|telecharge|download|downloading|downloads|installation|installing)\\b");

    private final Kind kind;
    private final String details;
    private final Integer percentage;
    private final boolean indeterminate;
    private final String distance;
    private final String arrival;

    private LiveActivityDetails(Kind kind, String details, Integer percentage, boolean indeterminate, String distance, String arrival) {
        this.kind = kind;
        this.details = details;
        this.percentage = percentage;
        this.indeterminate = indeterminate;
        this.distance = distance;
        this.arrival = arrival;
    }

    /** Returns null for notifications without compatible live-activity metadata. */
    public static LiveActivityDetails parse(
            String packageName, String category, boolean ongoing, boolean groupSummary,
            int progress, int maxProgress, boolean reportedIndeterminate,
            String title, String text, String bigText, String subText, String infoText) {
        if (groupSummary) return null;
        String pkg = packageName == null ? "" : packageName.toLowerCase(Locale.ROOT);
        String cat = category == null ? "" : category.toLowerCase(Locale.ROOT);
        String raw = String.join(" • ", clean(title), clean(bigText), clean(text), clean(subText), clean(infoText));
        String words = normalize(raw);
        String details = joinDetails(title, bigText, text, subText, infoText);
        if (clean(title).isEmpty() && details.isEmpty()) return null;

        boolean hasMeasured = maxProgress > 0 && progress >= 0 && !reportedIndeterminate;
        boolean progressSignal = maxProgress > 0 || reportedIndeterminate;
        // Notification progress is an explicit app-provided measurement; it is not interpreted as delivery/GPS ETA.
        Integer percentage = hasMeasured ? (int) (100L * Math.min(progress, maxProgress) / maxProgress) : null;
        boolean isKnownNav = pkg.equals("com.google.android.apps.maps") || pkg.equals("com.waze")
                || pkg.equals("net.osmand") || pkg.equals("net.osmand.plus") || pkg.equals("com.tomtom.gplay.navapp");
        String distance = match(DISTANCE, raw);
        String arrival = match(ARRIVAL, raw);
        boolean navSignal = ongoing && ("navigation".equals(cat) ||
                (isKnownNav && (distance != null || arrival != null || words.contains("tournez") || words.contains("turn "))));

        // Never reinterpret ordinary messages, emails or promotional notifications as shipment status.
        boolean privateOrPromo = "msg".equals(cat) || "email".equals(cat) || "promo".equals(cat)
                || "social".equals(cat);
        boolean parcelSignal = !privateOrPromo && DELIVERY_SOURCE.matcher(pkg).find()
                && PARCEL_WORDS.matcher(words).find() && PARCEL_STATUS.matcher(words).find();

        Kind kind;
        if (navSignal) kind = Kind.NAVIGATION;
        else if (parcelSignal) kind = Kind.DELIVERY;
        else if (progressSignal && !(hasMeasured && progress >= maxProgress && !ongoing)) {
            boolean download = pkg.equals("com.android.providers.downloads") || pkg.equals("com.android.vending")
                    || DOWNLOAD_WORDS.matcher(words).find();
            kind = download ? Kind.DOWNLOAD : Kind.TRANSFER;
        } else return null;

        return new LiveActivityDetails(kind, details,
                kind == Kind.NAVIGATION || kind == Kind.DELIVERY ? null : percentage,
                (kind == Kind.DOWNLOAD || kind == Kind.TRANSFER) && percentage == null,
                kind == Kind.NAVIGATION ? distance : null,
                kind == Kind.NAVIGATION ? arrival : null);
    }

    private static String joinDetails(String title, String... values) {
        String cleanTitle = clean(title);
        LinkedHashSet<String> fields = new LinkedHashSet<>();
        for (String value : values) {
            String field = clean(value);
            if (field.isEmpty() || field.equalsIgnoreCase(cleanTitle)) continue;
            // BIG_TEXT can contain the complete TEXT. Keep the more informative original, not duplicated snippets.
            boolean redundant = false;
            for (String existing : fields) if (existing.equalsIgnoreCase(field) || existing.contains(field)) {
                redundant = true;
                break;
            }
            if (!redundant) fields.add(field);
        }
        return limit(String.join(" • ", fields), 512);
    }

    private static String clean(String value) {
        return value == null ? "" : limit(value.trim().replaceAll("\\s+", " "), 256);
    }

    private static String limit(String value, int max) {
        if (value.length() <= max) return value;
        int end = max - 1;
        if (Character.isHighSurrogate(value.charAt(end - 1))) end--;
        return value.substring(0, end) + "…";
    }

    private static String normalize(String value) {
        return Normalizer.normalize(value.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
    }

    private static String match(Pattern pattern, String value) {
        Matcher matcher = pattern.matcher(value);
        return matcher.find() ? matcher.group().trim() : null;
    }

    public Kind getKind() { return kind; }
    public String getDetails() { return details; }
    public Integer getPercentage() { return percentage; }
    public boolean isIndeterminate() { return indeterminate; }
    public String getDistance() { return distance; }
    public String getArrival() { return arrival; }

    @Override public boolean equals(Object other) {
        if (!(other instanceof LiveActivityDetails)) return false;
        LiveActivityDetails d = (LiveActivityDetails) other;
        return kind == d.kind && indeterminate == d.indeterminate && details.equals(d.details)
                && Objects.equals(percentage, d.percentage) && Objects.equals(distance, d.distance)
                && Objects.equals(arrival, d.arrival);
    }

    @Override public int hashCode() {
        return Objects.hash(kind, details, percentage, indeterminate, distance, arrival);
    }
}
