package tn.essths.rh.entretien;

import tn.essths.rh.entretien.util.Config;

import java.util.logging.Logger;

/**
 * entretien-service entry point.
 * Settings (as -Dkey=value or environment variable): PORT (8082), DB_URL, SEED (true),
 * CANDIDATURE_SERVICE_URL (http://localhost:8081).
 */
public final class Main {

    private static final Logger LOG = Logger.getLogger(Main.class.getName());

    private Main() {
    }

    public static void main(String[] args) throws Exception {
        int port = Integer.parseInt(Config.get("PORT", "8082"));
        String dbUrl = Config.get("DB_URL", "jdbc:h2:file:./data/entretien-db");
        boolean seed = Boolean.parseBoolean(Config.get("SEED", "true"));
        String candidatureUrl = Config.get("CANDIDATURE_SERVICE_URL", "http://localhost:8081");

        App app = App.start(port, dbUrl, seed, candidatureUrl);
        Runtime.getRuntime().addShutdownHook(new Thread(app::stop));
        LOG.info("entretien-service démarré sur http://localhost:" + app.port()
                + " (base : " + dbUrl + ", candidature-service : " + candidatureUrl + ")");
    }
}
