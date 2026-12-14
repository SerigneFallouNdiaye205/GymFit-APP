package com.sallesport.model;

import com.sallesport.payment.ModePaiement;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Vue complète d'une facture, chargée par {@code FactureService.detail(int)}.
 * Cette classe ne contient aucune logique d'accès à la base : elle est
 * directement consommable par l'aperçu JavaFX et par le générateur PDF.
 */
public final class FactureDetail {

    private final int id;
    private final int membreId;
    private final String numero;
    private final LocalDate dateEmission;
    private final TypeFacture type;
    private final StatutFacture statut;
    private final AdherentInfo adherent;
    private final PaiementInfo paiement;
    private final List<LigneFacture> lignes;
    private final double sousTotal;
    private final double remise;
    private final double total;
    private final String factureOrigineNumero;
    private final String cheminPdf;

    private FactureDetail(Builder builder) {
        this.id = builder.id;
        this.membreId = builder.membreId;
        this.numero = Objects.requireNonNull(builder.numero, "numero");
        this.dateEmission = Objects.requireNonNull(builder.dateEmission, "dateEmission");
        this.type = Objects.requireNonNull(builder.type, "type");
        this.statut = Objects.requireNonNull(builder.statut, "statut");
        this.adherent = Objects.requireNonNull(builder.adherent, "adherent");
        this.paiement = Objects.requireNonNull(builder.paiement, "paiement");
        this.lignes = Collections.unmodifiableList(new ArrayList<>(builder.lignes));
        this.sousTotal = builder.sousTotal;
        this.remise = builder.remise;
        this.total = builder.total;
        this.factureOrigineNumero = builder.factureOrigineNumero;
        this.cheminPdf = builder.cheminPdf;
    }

    public static Builder builder() {
        return new Builder();
    }

    public int getId() {
        return id;
    }

    /** Identifiant de l'adhérent, utilisé pour le contrôle des droits. */
    public int getMembreId() {
        return membreId;
    }

    public String getNumero() {
        return numero;
    }

    public LocalDate getDateEmission() {
        return dateEmission;
    }

    public TypeFacture getType() {
        return type;
    }

    public StatutFacture getStatut() {
        return statut;
    }

    public AdherentInfo getAdherent() {
        return adherent;
    }

    public PaiementInfo getPaiement() {
        return paiement;
    }

    public List<LigneFacture> getLignes() {
        return lignes;
    }

    public double getSousTotal() {
        return sousTotal;
    }

    public double getRemise() {
        return remise;
    }

    public double getTotal() {
        return total;
    }

    public String getFactureOrigineNumero() {
        return factureOrigineNumero;
    }

    public String getCheminPdf() {
        return cheminPdf;
    }

    public boolean estAvoir() {
        return type.estAvoir();
    }

    public boolean estEnAttente() {
        return statut.estEnAttente();
    }

    public boolean estAnnulee() {
        return statut.estAnnulee();
    }

    public String titreDocument() {
        return estAvoir() ? "Avoir" : "Facture";
    }

    /** "Avoir sur la facture N° FAC-2026-0038", ou chaîne vide. */
    public String mentionAvoir() {
        if (!estAvoir() || factureOrigineNumero == null || factureOrigineNumero.isBlank()) {
            return "";
        }
        return "Avoir sur la facture N° " + factureOrigineNumero;
    }

    /**
     * Libellé du bloc de total :
     * "Total payé", "Total à payer" (en attente) ou "Total remboursé" (avoir).
     */
    public String libelleTotal() {
        if (estAvoir()) {
            return "Total remboursé";
        }
        if (estEnAttente()) {
            return "Total à payer";
        }
        return "Total payé";
    }

    /** Texte du pied de facture adapté au statut. */
    public String textePied() {
        if (estAnnulee()) {
            return "Cette facture a été annulée.";
        }
        if (estEnAttente()) {
            return "Cette facture est en attente de paiement.";
        }
        return "Cette facture fait office de reçu de paiement.";
    }

    /** Nom affiché dans la carte "Facturé à". */
    public String nomAdherent() {
        return adherent.nomComplet();
    }

    /** Numéro d'adhérent déjà formaté (GYM-000042). */
    public String numeroAdherent() {
        return adherent.numero();
    }

    public String telephoneAdherent() {
        return adherent.telephone();
    }

    public String libelleModePaiement() {
        return paiement.mode().getLibelle();
    }

    public String referencePaiement() {
        return paiement.reference();
    }

    public record AdherentInfo(String nomComplet, String numero, String telephone) {
        public AdherentInfo {
            nomComplet = nomComplet == null ? "" : nomComplet;
            numero = numero == null ? "" : numero;
            telephone = telephone == null ? "" : telephone;
        }
    }

    public record PaiementInfo(ModePaiement mode, String reference) {
        public PaiementInfo {
            mode = mode == null ? ModePaiement.ESPECES : mode;
            reference = reference == null ? "" : reference;
        }
    }

    public static final class Builder {
        private int id;
        private int membreId;
        private String numero;
        private LocalDate dateEmission;
        private TypeFacture type = TypeFacture.FACTURE_ABONNEMENT;
        private StatutFacture statut = StatutFacture.PAYEE;
        private AdherentInfo adherent = new AdherentInfo("", "", "");
        private PaiementInfo paiement = new PaiementInfo(ModePaiement.ESPECES, "");
        private List<LigneFacture> lignes = new ArrayList<>();
        private double sousTotal;
        private double remise;
        private double total;
        private String factureOrigineNumero;
        private String cheminPdf;

        public Builder id(int id) {
            this.id = id;
            return this;
        }

        public Builder membreId(int membreId) {
            this.membreId = membreId;
            return this;
        }

        public Builder numero(String numero) {
            this.numero = numero;
            return this;
        }

        public Builder dateEmission(LocalDate dateEmission) {
            this.dateEmission = dateEmission;
            return this;
        }

        public Builder type(TypeFacture type) {
            this.type = type;
            return this;
        }

        public Builder statut(StatutFacture statut) {
            this.statut = statut;
            return this;
        }

        public Builder adherent(AdherentInfo adherent) {
            this.adherent = adherent;
            return this;
        }

        public Builder paiement(PaiementInfo paiement) {
            this.paiement = paiement;
            return this;
        }

        public Builder lignes(List<LigneFacture> lignes) {
            this.lignes = lignes == null ? new ArrayList<>() : new ArrayList<>(lignes);
            return this;
        }

        public Builder sousTotal(double sousTotal) {
            this.sousTotal = sousTotal;
            return this;
        }

        public Builder remise(double remise) {
            this.remise = remise;
            return this;
        }

        public Builder total(double total) {
            this.total = total;
            return this;
        }

        public Builder factureOrigineNumero(String factureOrigineNumero) {
            this.factureOrigineNumero = factureOrigineNumero;
            return this;
        }

        public Builder cheminPdf(String cheminPdf) {
            this.cheminPdf = cheminPdf;
            return this;
        }

        public FactureDetail build() {
            return new FactureDetail(this);
        }
    }
}
