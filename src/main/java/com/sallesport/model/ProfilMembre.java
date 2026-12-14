package com.sallesport.model;

import java.time.LocalDate;

public record ProfilMembre(
        int id,
        String numeroMembre,
        String nom,
        String prenom,
        String sexe,
        LocalDate dateNaissance,
        String telephone,
        String email,
        String adresse,
        String photo,
        LocalDate dateInscription,
        String statut
) {
}
