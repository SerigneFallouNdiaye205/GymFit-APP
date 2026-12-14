package com.sallesport.model;

import java.time.LocalDateTime;

public class InscriptionSeance {

    private int id;
    private int membreId;
    private int seanceId;
    private LocalDateTime dateInscription;
    private String statut; // CONFIRMEE, ANNULEE, EN_ATTENTE

    public InscriptionSeance() {
    }

    public InscriptionSeance(int id, int membreId, int seanceId,
                              LocalDateTime dateInscription, String statut) {
        this.id = id;
        this.membreId = membreId;
        this.seanceId = seanceId;
        this.dateInscription = dateInscription;
        this.statut = statut;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getMembreId() { return membreId; }
    public void setMembreId(int membreId) { this.membreId = membreId; }

    public int getSeanceId() { return seanceId; }
    public void setSeanceId(int seanceId) { this.seanceId = seanceId; }

    public LocalDateTime getDateInscription() { return dateInscription; }
    public void setDateInscription(LocalDateTime dateInscription) { this.dateInscription = dateInscription; }

    public String getStatut() { return statut; }
    public void setStatut(String statut) { this.statut = statut; }
}
