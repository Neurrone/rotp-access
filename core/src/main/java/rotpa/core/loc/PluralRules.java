package rotpa.core.loc;

/**
 * Which counted form a number calls for, per language, following the CLDR
 * cardinal rules for the languages ROTP ships (its lang/ folder names). Ported
 * from endless-space-2-access's PluralRules.
 *
 * <p>Only the distinctions the mod's templates can express are modelled:
 * {@link Form#ONE} (the singular), {@link Form#FEW} (the Slavic and Romanian
 * paucal) and {@link Form#MANY} (everything else). A locale file writes the
 * MANY sentence under the plain key and the others under {@code key.one} and
 * {@code key.few}. A language without a singular (Chinese, Indonesian) uses the
 * plain key for every count. Negative counts take their absolute value's form.</p>
 */
public final class PluralRules {
    private PluralRules() {
    }

    public enum Form {
        ONE, FEW, MANY
    }

    public static Form of(String language, int count) {
        int n = count == Integer.MIN_VALUE ? Integer.MAX_VALUE : Math.abs(count);
        switch (language == null ? "en" : language) {
            case "zh":
            case "zh2":
            case "id":
                return Form.MANY;
            case "fr":
            case "pt":
                // French and Brazilian Portuguese put zero in the singular.
                return n <= 1 ? Form.ONE : Form.MANY;
            case "pl":
                if (n == 1) {
                    return Form.ONE;
                }
                return slavicFew(n) ? Form.FEW : Form.MANY;
            case "ru":
            case "uk":
            case "sr":
            case "sr2":
                // 21, 31, ... take the singular too.
                if (n % 10 == 1 && n % 100 != 11) {
                    return Form.ONE;
                }
                return slavicFew(n) ? Form.FEW : Form.MANY;
            case "sk":
                if (n == 1) {
                    return Form.ONE;
                }
                return n >= 2 && n <= 4 ? Form.FEW : Form.MANY;
            case "ro":
                if (n == 1) {
                    return Form.ONE;
                }
                int teens = n % 100;
                return n == 0 || (teens >= 2 && teens <= 19) ? Form.FEW : Form.MANY;
            default:
                return n == 1 ? Form.ONE : Form.MANY;
        }
    }

    // Ends in 2, 3 or 4, except 12 to 14.
    private static boolean slavicFew(int n) {
        int last = n % 10;
        int teens = n % 100;
        return last >= 2 && last <= 4 && (teens < 12 || teens > 14);
    }
}
