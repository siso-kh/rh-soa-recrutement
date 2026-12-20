package tn.essths.rh.candidature.resource;

import tn.essths.rh.candidature.model.StatutOffre;
import tn.essths.rh.candidature.model.dto.OffreRequest;
import tn.essths.rh.candidature.model.dto.OffreResponse;
import tn.essths.rh.candidature.resource.RestRouter.Request;
import tn.essths.rh.candidature.resource.RestRouter.Response;
import tn.essths.rh.candidature.service.OffreService;

public final class OffreResource {

    private final OffreService service;

    public OffreResource(OffreService service) {
        this.service = service;
    }

    public void register(RestRouter router) {
        router.get("/offres", this::list)
                .post("/offres", this::create)
                .get("/offres/{id}", this::get)
                .put("/offres/{id}", this::update)
                .delete("/offres/{id}", this::delete);
    }

    private Response list(Request r) {
        return Response.ok(service.list(r.queryEnum("statut", StatutOffre.class), r.query("departement")));
    }

    private Response create(Request r) {
        OffreResponse created = service.create(r.json(OffreRequest.class));
        return Response.created(created, "/offres/" + created.id());
    }

    private Response get(Request r) {
        return Response.ok(service.get(r.id("id")));
    }

    private Response update(Request r) {
        return Response.ok(service.update(r.id("id"), r.json(OffreRequest.class)));
    }

    private Response delete(Request r) {
        service.delete(r.id("id"));
        return Response.noContent();
    }
}
