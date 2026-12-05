package com.aziz.gateway.util.enums;

public enum Role {
    CUSTOMER, ADMIN;

    public String authority() {
        return "ROLE_" + name();
    }
}