package com.sallesport.dao;

import com.sallesport.model.ParcoursMembre;
import com.sallesport.shared.enums.StatutEntrainement;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** API membre en lecture seule, sans identifiant fourni par l'écran. */
public class MemberParcoursService {

    private final ParcoursMembreService parcoursService;

    public MemberParcoursService() {
        this(new ParcoursMembreService());
    }

    public MemberParcoursService(ParcoursMembreService parcoursService) {
        this.parcoursService = parcoursService;
    }

    public ParcoursMembre.Dossier lireMonParcours() {
        return parcoursService.lireMonDossier();
    }

    public List<ParcoursMembre.PropositionObjectif> lireMesPropositionsObjectifs() {
        return parcoursService.lireMesPropositionsObjectifs();
    }

    public int proposerObjectif(String titre, String description, LocalDate echeance) {
        return parcoursService.proposerObjectif(titre, description, echeance);
    }

    public int demarrerEntrainement(int versionId, int entrainementProgrammeId) {
        return parcoursService.demarrerEntrainement(versionId, entrainementProgrammeId);
    }

    public void declarerExerciceEffectue(int exerciceId, Integer repetitions, BigDecimal charge, String note) {
        parcoursService.declarerExerciceEffectue(exerciceId, repetitions, charge, note);
    }

    public void terminerEntrainement(int entrainementId, StatutEntrainement statut, String note) {
        parcoursService.terminerEntrainement(entrainementId, statut, note);
    }
}
