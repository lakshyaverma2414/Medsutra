package com.medsutra.security;

public final class RoleAccess {
    private RoleAccess() {}
    public static final String ADMIN = "hasRole('HOSPITAL_ADMIN')";
    public static final String CLINICAL = "hasAnyRole('HOSPITAL_ADMIN','DOCTOR','NURSE')";
    public static final String DOCTOR = "hasAnyRole('HOSPITAL_ADMIN','DOCTOR')";
    public static final String LAB = "hasAnyRole('HOSPITAL_ADMIN','DOCTOR','LAB_TECHNICIAN')";
    public static final String PHARMACY = "hasAnyRole('HOSPITAL_ADMIN','DOCTOR','PHARMACIST')";
    public static final String BILLING = "hasAnyRole('HOSPITAL_ADMIN','BILLING_STAFF')";
    public static final String EMERGENCY = "hasAnyRole('HOSPITAL_ADMIN','DOCTOR','NURSE','EMERGENCY_COORDINATOR')";
    public static final String FRONT_DESK = "hasAnyRole('HOSPITAL_ADMIN','RECEPTIONIST','NURSE','DOCTOR')";
}
