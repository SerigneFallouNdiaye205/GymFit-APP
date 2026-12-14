package com.sallesport.shell;


public interface VueGymFit {

    void setShell(ShellController shell);

    default void setNavigationKey(String cle) {}

    /**
     * Libère les ressources propres à l'écran (webcam, minuteries...).
     * Appelé par la coquille avant de charger un autre écran.
     */
    default void fermer() {}
}
