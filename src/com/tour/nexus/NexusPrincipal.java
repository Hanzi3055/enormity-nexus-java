package com.tour.nexus;

public class NexusPrincipal {
    private final Integer userId;
    private final String userName;
    private final Integer companyId;
    private final String companyCode;
    private final long expiresAt;

    public NexusPrincipal(Integer userId, String userName, Integer companyId, String companyCode, long expiresAt) {
        this.userId = userId;
        this.userName = userName;
        this.companyId = companyId;
        this.companyCode = companyCode;
        this.expiresAt = expiresAt;
    }

    public Integer getUserId() {
        return this.userId;
    }

    public String getUserName() {
        return this.userName;
    }

    public Integer getCompanyId() {
        return this.companyId;
    }

    public String getCompanyCode() {
        return this.companyCode;
    }

    public long getExpiresAt() {
        return this.expiresAt;
    }
}
