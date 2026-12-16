package com.medsutra.doctor;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;

@Entity
@Table(name = "Doctor")
@Getter
@Setter
@NoArgsConstructor
public class Doctor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private String name;

    @JdbcTypeCode(SqlTypes.ARRAY)
    private String[] specialization;

    @Column(name = "hospitalId")
    private Integer hospitalId;

    private String phone;

    private String email;

    private String qualification;

    private Integer experienceYears;

    private BigDecimal consultationFee = BigDecimal.ZERO;

    private String department;

    private String status = "ACTIVE";
}