package tn.essths.rh.entretien.resource;

import tn.essths.rh.entretien.model.dto.IntervieweurRequest;
import tn.essths.rh.entretien.model.dto.IntervieweurResponse;
import tn.essths.rh.entretien.resource.RestRouter.Request;
import tn.essths.rh.entretien.resource.RestRouter.Response;
import tn.essths.rh.entretien.service.ApiException;
import tn.essths.rh.entretien.service.IntervieweurService;

public final class IntervieweurResource {

    private final IntervieweurService service;

    public IntervieweurResource(IntervieweurService service) {
        this.service = service;
    }

    public void register(RestRouter router) {
        router.get("/intervieweurs", this::list)
                .post("/intervieweurs", this::create)
                .get("/intervieweurs/{id}", this::get)
                .put("/intervieweurs/{id}", this::update)
                .delete("/intervieweurs/{id}", this::delete);
    }

    private Response list(Request r) {
        String actif = r.query("actif");
        if (actif != null && !actif.equalsIgnoreCase("true") && !actif.equalsIgnoreCase("false")) {
            throw ApiException.badRequest("PARAMETRE_INVALIDE", "Le paramètre 'actif' doit valoir true ou false");
        }
        return Response.ok(service.list(actif == null ? null : Boolean.valueOf(actif)));
    }

    private Response create(Request r) {
        IntervieweurResponse created = service.create(r.json(IntervieweurRequest.class));
        return Response.created(created, "/intervieweurs/" + created.id());
    }

    private Response get(Request r) {
        return Response.ok(service.get(r.id("id")));
    }

    private Response update(Request r) {
        return Response.ok(service.update(r.id("id"), r.json(IntervieweurRequest.class)));
    }

    private Response delete(Request r) {
        service.delete(r.id("id"));
        return Response.noContent();
    }
}
