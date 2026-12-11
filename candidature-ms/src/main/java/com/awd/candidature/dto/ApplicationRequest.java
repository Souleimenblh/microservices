package com.awd.candidature.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record ApplicationRequest(
        @NotNull(message = "candidateId is required")
        Long candidateId,

        @NotNull(message = "jobId is required")
        Long jobId,

        @NotBlank(message = "motivation is required")
        String motivation,

        LocalDate applicationDate
) {
}
