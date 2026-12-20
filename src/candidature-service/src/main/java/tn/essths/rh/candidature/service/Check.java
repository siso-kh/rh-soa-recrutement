package tn.essths.rh.candidature.service;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Collects field errors so the client gets all of them in one 400 instead of one at a time. */
final class Check {

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final List<String> errors = new ArrayList<>();

    static Check start() {
        return new Check();
    }

    /** Returns the trimmed value, or null when blank and optional. */
    String text(String field, String value, boolean required, int max) {
        String trimmed = value == null ? "" : value.trim();
        if (trimmed.isEmpty()) {
            if (required) {
                errors.add(field + " est obligatoire");
            }
            return null;
        }
        if (trimmed.length() > max) {
            errors.add(field + " ne doit pas dépasser " + max + " caractères");
        }
        return trimmed;
    }

    /** Returns the trimmed, lower-cased email. */
    String email(String field, String value) {
        String trimmed = text(field, value, true, 150);
        if (trimmed != null && !EMAIL.matcher(trimmed).matches()) {
            errors.add(field + " n'est pas une adresse e-mail valide");
        }
        return trimmed == null ? null : trimmed.toLowerCase();
    }

    Check that(boolean ok, String message) {
        if (!ok) {
            errors.add(message);
        }
        return this;
    }

    void done() {
        if (!errors.isEmpty()) {
            throw new ApiException(400, "VALIDATION_ECHOUEE", "Données invalides", List.copyOf(errors));
        }
    }
}
