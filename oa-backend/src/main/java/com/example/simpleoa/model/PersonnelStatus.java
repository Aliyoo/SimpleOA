package com.example.simpleoa.model;

/**
 * 人员状态枚举
 * 用于标识用户的工作状态
 */
public enum PersonnelStatus {
    ACTIVE("在职"),
    RESIGNED("离职"),
    SUSPENDED("停职"),
    PROBATION("试用期");

    private final String displayName;

    PersonnelStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
