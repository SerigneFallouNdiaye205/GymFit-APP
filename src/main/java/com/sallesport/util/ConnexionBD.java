package com.sallesport.util;

import com.sallesport.database.ConnectionManager;

import java.sql.Connection;


public class ConnexionBD {

    private ConnexionBD() {}

    @Deprecated
    public static Connection getConnexion() {
        return ConnectionManager.obtenirConnexion();
    }

    @Deprecated
    public static boolean baseJoignable() {
        return ConnectionManager.baseJoignable();
    }

    @Deprecated
    public static void fermerConnexion() {
        ConnectionManager.fermer();
    }
}
