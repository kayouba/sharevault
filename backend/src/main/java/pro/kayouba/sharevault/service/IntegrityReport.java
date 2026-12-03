package pro.kayouba.sharevault.service;

/**
 * Résultat de la vérification d'une chaîne d'audit.
 *
 * @param entriesChecked   nombre d'entrées vérifiées avant la première rupture, ou au total si la chaîne est valide
 * @param firstBrokenIndex position (à partir de 0) de la première entrée invalide, {@code null} si la chaîne est valide
 */
public record IntegrityReport(boolean valid, int entriesChecked, Integer firstBrokenIndex) {

    public static IntegrityReport valid(int entriesChecked) {
        return new IntegrityReport(true, entriesChecked, null);
    }

    public static IntegrityReport brokenAt(int index) {
        return new IntegrityReport(false, index, index);
    }
}
