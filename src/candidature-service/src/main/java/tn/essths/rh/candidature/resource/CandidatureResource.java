package tn.essths.rh.candidature.resource;

import tn.essths.rh.candidature.model.StatutCandidature;
import tn.essths.rh.candidature.model.dto.CandidatureRequest;
import tn.essths.rh.candidature.model.dto.CandidatureResponse;
import tn.essths.rh.candidature.model.dto.StatutRequest;
import tn.essths.rh.candidature.resource.RestRouter.Request;
import tn.essths.rh.candidature.resource.RestRouter.Response;
import tn.essths.rh.candidature.service.CandidatureService;

public final class CandidatureResource {

    private final CandidatureService service;

    public CandidatureResource(CandidatureService service) {
        this.service = service;
    }

    public void register(RestRouter router) {
        router.get("/candidatures", this::list)
                .post("/candidatures", this::create)
                .get("/candidatures/{id}", this::get)
                .put("/candidatures/{id}", this::update)
                .put("/candidatures/{id}/statut", this::changeStatut)
                .delete("/candidatures/{id}", this::delete);
    }

    private Response list(Request r) {
        return Response.ok(service.list(r.queryEnum("statut", StatutCandidature.class),
                r.queryLong("offreId"), r.query("email")));
    }

    private Response create(Request r) {
        CandidatureResponse created = service.create(r.json(CandidatureRequest.class));
        return Response.created(created, "/candidatures/" + created.id());
    }

    private Response get(Request r) {
        return Response.ok(service.get(r.id("id")));
    }

    private Response update(Request r) {
        return Response.ok(service.update(r.id("id"), r.json(CandidatureRequest.class)));
    }

    private Response changeStatut(Request r) {
        return Response.ok(service.changeStatut(r.id("id"), r.json(StatutRequest.class)));
    }

    private Response delete(Request r) {
        service.delete(r.id("id"));
        return Response.noContent();
    }
}
