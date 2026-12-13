package com.area.core.entity;

public enum AlertStatus {
    OPEN, CLAIMED, RESOLVED;

    public boolean isActive() {
        return this != RESOLVED;
    }
}
