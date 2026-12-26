package tn.essths.rh.onboardingorchestrator.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "onboarding_sagas")
public class OnboardingSaga {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String candidatureId;
    private String emailPro;
    private String role;
    private String typeMateriel;
    private String accesId;
    private String materielId;
    @Column(length = 2000)
    private String lastError;

    @Enumerated(EnumType.STRING)
    private SagaStatus status = SagaStatus.PENDING;

    public Long getId() { return id; }
    public String getCandidatureId() { return candidatureId; }
    public void setCandidatureId(String candidatureId) { this.candidatureId = candidatureId; }
    public String getEmailPro() { return emailPro; }
    public void setEmailPro(String emailPro) { this.emailPro = emailPro; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public String getTypeMateriel() { return typeMateriel; }
    public void setTypeMateriel(String typeMateriel) { this.typeMateriel = typeMateriel; }
    public String getAccesId() { return accesId; }
    public void setAccesId(String accesId) { this.accesId = accesId; }
    public String getMaterielId() { return materielId; }
    public void setMaterielId(String materielId) { this.materielId = materielId; }
    public String getLastError() { return lastError; }
    public void setLastError(String lastError) { this.lastError = lastError; }
    public SagaStatus getStatus() { return status; }
    public void setStatus(SagaStatus status) { this.status = status; }
}