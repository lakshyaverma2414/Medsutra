package com.medsutra.ward;

import java.math.BigDecimal;
import java.util.List;

public record DischargeReadiness(
        Integer admissionId,
        boolean ready,
        List<String> blockers,
        List<String> warnings,
        BigDecimal outstandingBalance
) {}
