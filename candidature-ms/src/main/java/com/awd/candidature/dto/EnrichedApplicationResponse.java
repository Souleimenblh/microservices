package com.awd.candidature.dto;

import java.time.LocalDate;

public record EnrichedApplicationResponse(
        Long id,
        String motivation,
        LocalDate applicationDate,
        Candidate candidate,
        JobDto job
) {
}
