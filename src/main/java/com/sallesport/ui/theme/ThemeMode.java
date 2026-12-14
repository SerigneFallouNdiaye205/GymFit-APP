package com.sallesport.ui.theme;

public enum ThemeMode {

    CLAIR("clair"),

    SOMBRE("sombre");

    private final String cle;

    ThemeMode(String cle) {
        this.cle = cle;
    }

    public String getCle() {
        return cle;
    }

    public static ThemeMode depuisCle(String cle) {
        if (cle != null) {
            for (ThemeMode mode : values()) {
                if (mode.cle.equalsIgnoreCase(cle)) {
                    return mode;
                }
            }
        }
        return CLAIR;
    }
}
