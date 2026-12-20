package tn.essths.rh.entretien.resource;

import tn.essths.rh.entretien.model.DecisionFinale;
import tn.essths.rh.entretien.model.StatutEntretien;
import tn.essths.rh.entretien.model.dto.DecisionRequest;
import tn.essths.rh.entretien.model.dto.EntretienRequest;
import tn.essths.rh.entretien.model.dto.EntretienResponse;
import tn.essths.rh.entretien.model.dto.FeedbackRequest;
import tn.essths.rh.entretien.resource.RestRouter.Request;
import tn.essths.rh.entretien.resource.RestRouter.Response;
import tn.essths.rh.entretien.service.EntretienService;

public final class EntretienResource {

    private final EntretienService service;

    public EntretienResource(EntretienService service) {
        this.service = service;
    }

    public void register(RestRouter router) {
        router.get("/entretiens", this::list)
                .post("/entretiens", this::create)
                .get("/entretiens/{id}", this::get)
                .put("/entretiens/{id}", this::update)
                .delete("/entretiens/{id}", this::delete)
                .post("/entretiens/{id}/annuler", this::annuler)
                .post("/entretiens/{id}/feedback", this::feedback)
                .post("/entretiens/{id}/decision", this::decision);
    }

    private Response list(Request r) {
        return Response.ok(service.list(r.queryLong("candidatureId"), r.queryLong("intervieweurId"),
                r.queryEnum("statut", StatutEntretien.class), r.queryEnum("decision", DecisionFinale.class)));
    }

    private Response create(Request r) {
        EntretienResponse created = service.planifier(r.json(EntretienRequest.class));
        return Response.created(created, "/entretiens/" + created.id());
    }

    private Response get(Request r) {
        return Response.ok(service.get(r.id("id")));
    }

    private Response update(Request r) {
        return Response.ok(service.modifier(r.id("id"), r.json(EntretienRequest.class)));
    }

    private Response delete(Request r) {
        service.delete(r.id("id"));
        return Response.noContent();
    }

    private Response annuler(Request r) {
        return Response.ok(service.annuler(r.id("id")));
    }

    private Response feedback(Request r) {
        return Response.ok(service.feedback(r.id("id"), r.json(FeedbackRequest.class)));
    }

    private Response decision(Request r) {
        return Response.ok(service.decider(r.id("id"), r.json(DecisionRequest.class)));
    }
}
