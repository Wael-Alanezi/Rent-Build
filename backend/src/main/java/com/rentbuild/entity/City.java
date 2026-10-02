package com.rentbuild.entity;

public enum City {
    RIYADH("Riyadh"),
    JEDDAH("Jeddah"),
    DAMMAM("Dammam"),
    MAKKAH("Makkah"),
    MADINAH("Madinah"),
    KHOBAR("Khobar");

    private final String label;

    City(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
