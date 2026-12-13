package dev.perimeter.core.entity;

public enum AlertStatus {
    OPEN, CLAIMED, RESOLVED;

    public boolean isActive() {
        return this != RESOLVED;
    }
}
