package io.casehub.neocortex.cognitive.tck;

import java.util.Map;

/**
 * One row of {@code results.yaml}: an entry run on one arm with one model, {@code n} calls per form. {@code more} is
 * the count of the expected word in the form where it should come more often, {@code less} in the other form.
 * Every row is our own experiment.
 */
public record Result(Map<String, Object> raw) {

    public static final String BRIEFED = "briefed", EMERGENT = "emergent";

    public String entry() {return text("entry");}

    public String arm() {return text("arm");}

    public String model() {return text("model");}

    public String date() {return text("date");}

    /** The protocol section that holds the prediction and the result. */
    public String evidence() {return text("evidence");}

    /** The file of raw replies, as a path from the repository root. */
    public String data() {return text("data");}

    public String verdict() {return text("verdict");}

    public int n() {return Integer.parseInt(text("n"));}

    public int more() {return Integer.parseInt(text("more"));}

    public int less() {return Integer.parseInt(text("less"));}

    /**
     * The model of every role the run used, as the runner wrote it ({@link Roles}); empty for rows from before the
     * runner recorded it, where {@link #model()} is the one model of the run.
     */
    @SuppressWarnings("unchecked")
    public Map<String, String> roles() {
        var out = new java.util.LinkedHashMap<String, String>();
        if (raw.get("roles") instanceof Map<?, ?> m) {((Map<String, Object>) m).forEach((k, v) -> out.put(k, String.valueOf(v)));}
        return out;
    }

    /** The degree of the result: {@code more} minus {@code less}, over {@code n}. */
    public double contrast() {return Verdict.contrast(more(), less(), n());}

    public String text(String key) {return Kit.text(raw, key);}

    /** "entry arm model", for messages. */
    public String cell() {return entry() + " " + arm() + " " + model();}
}
