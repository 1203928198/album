package com.example.ht.ocres;

import java.util.*;

public final class OcrTaskQueues {
    public static final List<String> TYPES = Collections.unmodifiableList(Arrays.asList(
            "single_transfer", "batch_transfer", "auto_transfer", "one_click_move", "auto_move", "single_move"));
    public static final String EXCHANGE = "ocr.task.es.exchange";
    public static final String DEAD_EXCHANGE = "ocr.task.es.dead.exchange";
    private OcrTaskQueues() {}
    public static String normal(String type) { check(type); return "ocr.task.es."+type+".queue"; }
    public static String dead(String type) { check(type); return "ocr.task.es."+type+".dead.queue"; }
    public static void check(String type) {
        if (!TYPES.contains(type)) throw new IllegalArgumentException("Unknown OCR task product_type: "+type);
    }
}
