package com.sallesport.dao;

import java.util.List;

public interface DAO<T> {

    boolean ajouter(T objet);

    boolean modifier(T objet);

    boolean supprimer(int id);

    T rechercherParId(int id);

    List<T> listerTout();
}