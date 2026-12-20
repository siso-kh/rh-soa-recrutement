package tn.essths.rh.candidature;

import com.sun.net.httpserver.HttpServer;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import tn.essths.rh.candidature.resource.CandidatureResource;
import tn.essths.rh.candidature.resource.OffreResource;
import tn.essths.rh.candidature.resource.RestRouter;
import tn.essths.rh.candidature.resource.RestRouter.Response;
import tn.essths.rh.candidature.service.CandidatureService;
import tn.essths.rh.candidature.service.Db;
import tn.essths.rh.candidature.service.OffreService;
import tn.essths.rh.candidature.service.Seed;
import tn.essths.rh.candidature.util.Config;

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

    public static App start(int port, String dbUrl, boolean seed) throws IOException {
        Map<String, Object> overrides = new HashMap<>();
        overrides.put("jakarta.persistence.jdbc.url", dbUrl);
        EntityManagerFactory emf = Persistence.createEntityManagerFactory("candidaturePU", overrides);
        Db db = new Db(emf);
        if (seed) {
            Seed.run(db);
        }

        RestRouter router = new RestRouter();
        router.get("/health", r -> Response.ok(Map.of("service", "candidature-service", "status", "UP")));
        new OffreResource(new OffreService(db)).register(router);
        new CandidatureResource(new CandidatureService(db)).register(router);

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
