package com.example.simpleoa.model;

public enum ProjectStatus {
    PLANNING,
    IN_PROGRESS,
    COMPLETED,
    CANCELLED,
    REQUIREMENT,
    DEVELOPMENT,
    DESIGN,
    ACCEPTANCE,
    CLOSED;

    public boolean isClosedOrCompleted() {
        return this == CLOSED || this == COMPLETED;
    }
}
