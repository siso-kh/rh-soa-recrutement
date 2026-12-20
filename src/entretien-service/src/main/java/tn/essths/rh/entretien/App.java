package tn.essths.rh.entretien;

import com.sun.net.httpserver.HttpServer;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import tn.essths.rh.entretien.client.CandidatureClient;
import tn.essths.rh.entretien.resource.EntretienResource;
import tn.essths.rh.entretien.resource.IntervieweurResource;
import tn.essths.rh.entretien.resource.RestRouter;
import tn.essths.rh.entretien.resource.RestRouter.Response;
import tn.essths.rh.entretien.service.Db;
import tn.essths.rh.entretien.service.EntretienService;
import tn.essths.rh.entretien.service.IntervieweurService;
import tn.essths.rh.entretien.service.Seed;
import tn.essths.rh.entretien.util.Config;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Wires database, services and HTTP server together. Tests start it on port 0 with an in-memory database. */
public final class App {

    private final HttpServer server;
    private final ExecutorService pool;
    private final EntityManagerFactory emf;

    private App(HttpServer server, ExecutorService pool, EntityManagerFactory emf) {
        this.server = server;
        this.pool = pool;
        this.emf = emf;
    }

    public static App start(int port, String dbUrl, boolean seed, String candidatureServiceUrl) throws IOException {
        Map<String, Object> overrides = new HashMap<>();
        overrides.put("jakarta.persistence.jdbc.url", dbUrl);
        EntityManagerFactory emf = Persistence.createEntityManagerFactory("entretienPU", overrides);
        Db db = new Db(emf);
        if (seed) {
            Seed.run(db);
        }

        RestRouter router = new RestRouter();
        router.get("/health", r -> Response.ok(Map.of("service", "entretien-service", "status", "UP")));
        new IntervieweurResource(new IntervieweurService(db)).register(router);
        new EntretienResource(new EntretienService(db, new CandidatureClient(candidatureServiceUrl))).register(router);

        // Opt-in only (DEBUG_ENDPOINTS=true): lets you show the 500 handler during a demo or in Postman.
        if (Boolean.parseBoolean(Config.get("DEBUG_ENDPOINTS", "false"))) {
            router.get("/debug/erreur", r -> {
                throw new IllegalStateException("Erreur simulée pour la démonstration");
            });
        }

        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", router);
        ExecutorService pool = Executors.newFixedThreadPool(8);
        server.setExecutor(pool);
        server.start();
        return new App(server, pool, emf);
    }

    public int port() {
        return server.getAddress().getPort();
    }

    public void stop() {
        server.stop(0);
        pool.shutdownNow();
        emf.close();
    }
}
