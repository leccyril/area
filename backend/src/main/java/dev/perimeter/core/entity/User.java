package dev.perimeter.core.entity;

public record User(String username, Role role) {

    public boolean isSupervisor() {
        return role == Role.SUPERVISOR;
    }
}
