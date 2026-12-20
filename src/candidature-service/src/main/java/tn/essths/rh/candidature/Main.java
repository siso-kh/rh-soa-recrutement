package tn.essths.rh.candidature;

import tn.essths.rh.candidature.util.Config;

import java.util.logging.Logger;

/**
 * candidature-service entry point.
 * Settings (as -Dkey=value or environment variable): PORT (8081), DB_URL, SEED (true).
 */
public final class Main {

    private static final Logger LOG = Logger.getLogger(Main.class.getName());

    private Main() {
    }

    public static void main(String[] args) throws Exception {
        int port = Integer.parseInt(Config.get("PORT", "8081"));
        String dbUrl = Config.get("DB_URL", "jdbc:h2:file:./data/candidature-db");
        boolean seed = Boolean.parseBoolean(Config.get("SEED", "true"));

        App app = App.start(port, dbUrl, seed);
        Runtime.getRuntime().addShutdownHook(new Thread(app::stop));
        LOG.info("candidature-service démarré sur http://localhost:" + app.port() + " (base : " + dbUrl + ")");
    }
}
