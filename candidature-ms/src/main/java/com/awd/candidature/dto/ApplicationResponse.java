package com.awd.candidature.dto;

import java.time.LocalDate;

public record ApplicationResponse(
        Long id,
        Long candidateId,
        Long jobId,
        String motivation,
        LocalDate applicationDate
) {
}
