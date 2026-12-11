package com.awd.candidature.dto;

public record Candidate(
        Long id,
        String firstname,
        String lastname,
        String email,
        Address address
) {
}
