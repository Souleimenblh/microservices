package com.awd.candidature.controller;

import com.awd.candidature.dto.ApplicationRequest;
import com.awd.candidature.dto.ApplicationResponse;
import com.awd.candidature.dto.Candidate;
import com.awd.candidature.dto.EnrichedApplicationResponse;
import com.awd.candidature.feignClient.CandidatClient;
import com.awd.candidature.service.ApplicationService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/mic3/candidature")
public class ApplicationController {

    private final ApplicationService applicationService;
    private final CandidatClient candidatClient;

    public ApplicationController(ApplicationService applicationService, CandidatClient candidatClient) {
        this.applicationService = applicationService;
        this.candidatClient = candidatClient;
    }

    /** Demo endpoint: calls CANDIDAT via OpenFeign. */
    @GetMapping("/candidat/{id}")
    public Candidate getCandidateDemo(@PathVariable Long id) {
        return candidatClient.findById(id);
    }

    @GetMapping("/applications")
    public List<ApplicationResponse> findAll(
            @RequestParam(required = false) Long candidateId,
            @RequestParam(required = false) Long jobId) {
        return applicationService.findAll(candidateId, jobId);
    }

    @GetMapping("/applications/{id}")
    public EnrichedApplicationResponse findById(@PathVariable Long id) {
        return applicationService.findByIdEnriched(id);
    }

    @PostMapping("/applications")
    public ResponseEntity<ApplicationResponse> create(@Valid @RequestBody ApplicationRequest request) {
        ApplicationResponse created = applicationService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    public record ApplicationUpdateRequest(String motivation, LocalDate applicationDate) {}

    @PutMapping("/applications/{id}")
    public ApplicationResponse update(@PathVariable Long id, @RequestBody ApplicationUpdateRequest request) {
        return applicationService.update(id, request.motivation(), request.applicationDate());
    }

    @DeleteMapping("/applications/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        applicationService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
