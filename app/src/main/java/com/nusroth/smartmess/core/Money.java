package com.nusroth.smartmess.core;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Amounts are stored as whole paisa (1 taka = 100 paisa) so sums never drift. */
public final class Money {
    private Money() { }

    private static final DecimalFormat WHOLE = new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(Locale.US));
    private static final DecimalFormat FRACTION = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.US));

    /** "1250.5" -> 125050. Returns -1 when the text is not a valid positive amount. */
    public static long parse(String text) {
        if (text == null) return -1;
        String t = text.trim().replace(",", "").replace("৳", "");
        if (t.isEmpty()) return -1;
        try {
            BigDecimal v = new BigDecimal(t);
            if (v.signum() <= 0 || v.scale() > 2) return -1;
            return v.movePointRight(2).longValueExact();
        } catch (NumberFormatException | ArithmeticException e) {
            return -1;
        }
    }

    /** 125050 -> "৳1,250.50", 125000 -> "৳1,250". */
    public static String format(long paisa) {
        String sign = paisa < 0 ? "-" : "";
        long abs = Math.abs(paisa);
        String body = abs % 100 == 0
                ? WHOLE.format(abs / 100)
                : FRACTION.format(BigDecimal.valueOf(abs, 2));
        return sign + "৳" + body;
    }

    /** Plain text for an edit box: 125050 -> "1250.5". */
    public static String toInput(long paisa) {
        return BigDecimal.valueOf(paisa, 2).stripTrailingZeros().toPlainString();
    }

    /** Meal rate in taka with two decimals, e.g. 62.37. */
    public static String rate(double paisaPerMeal) {
        return "৳" + BigDecimal.valueOf(paisaPerMeal / 100.0).setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    /** 1.5 -> "1.5", 2.0 -> "2". */
    public static String meals(double count) {
        return BigDecimal.valueOf(count).stripTrailingZeros().toPlainString();
    }
}
