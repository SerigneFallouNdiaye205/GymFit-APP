package com.sallesport.model;

import java.time.LocalDate;
import java.time.LocalTime;

public record SeanceSaisie(int coachId, String nom, String type, String niveau, LocalDate date,
                           LocalTime debut, LocalTime fin, String salle, int capacite) {
}
