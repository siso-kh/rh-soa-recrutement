package tn.essths.rh.entretien.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * An interview. candidatureId points at a row in another service's database, so it is a plain
 * number, not a JPA relation: each service owns its own data.
 */
@Entity
@Table(name = "entretien", indexes = @Index(name = "idx_entretien_candidature", columnList = "candidature_id"))
public class Entretien {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "candidature_id", nullable = false)
    private Long candidatureId;

    @ManyToOne(optional = false, fetch = FetchType.EAGER)
    @JoinColumn(name = "intervieweur_id", nullable = false)
    private Intervieweur intervieweur;

    @Column(name = "date_heure", nullable = false)
    private LocalDateTime dateHeure;

    @Column(name = "duree_minutes", nullable = false)
    private int dureeMinutes = 45;

    @Column(length = 200)
    private String lieu;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutEntretien statut = StatutEntretien.PLANIFIE;

    /** Score from 1 to 5, set with the feedback. */
    private Integer note;

    @Column(length = 2000)
    private String feedback;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DecisionFinale decision = DecisionFinale.EN_ATTENTE;

    @Column(name = "commentaire_decision", length = 1000)
    private String commentaireDecision;

    @Column(name = "date_decision")
    private LocalDateTime dateDecision;

    public Long getId() {
        return id;
    }

    public Long getCandidatureId() {
        return candidatureId;
    }

    public void setCandidatureId(Long candidatureId) {
        this.candidatureId = candidatureId;
    }

    public Intervieweur getIntervieweur() {
        return intervieweur;
    }

    public void setIntervieweur(Intervieweur intervieweur) {
        this.intervieweur = intervieweur;
    }

    public LocalDateTime getDateHeure() {
        return dateHeure;
    }

    public void setDateHeure(LocalDateTime dateHeure) {
        this.dateHeure = dateHeure;
    }

    public int getDureeMinutes() {
        return dureeMinutes;
    }

    public void setDureeMinutes(int dureeMinutes) {
        this.dureeMinutes = dureeMinutes;
    }

    public String getLieu() {
        return lieu;
    }

    public void setLieu(String lieu) {
        this.lieu = lieu;
    }

    public StatutEntretien getStatut() {
        return statut;
    }

    public void setStatut(StatutEntretien statut) {
        this.statut = statut;
    }

    public Integer getNote() {
        return note;
    }

    public void setNote(Integer note) {
        this.note = note;
    }

    public String getFeedback() {
        return feedback;
    }

    public void setFeedback(String feedback) {
        this.feedback = feedback;
    }

    public DecisionFinale getDecision() {
        return decision;
    }

    public void setDecision(DecisionFinale decision) {
        this.decision = decision;
    }

    public String getCommentaireDecision() {
        return commentaireDecision;
    }

    public void setCommentaireDecision(String commentaireDecision) {
        this.commentaireDecision = commentaireDecision;
    }

    public LocalDateTime getDateDecision() {
        return dateDecision;
    }

    public void setDateDecision(LocalDateTime dateDecision) {
        this.dateDecision = dateDecision;
    }
}
