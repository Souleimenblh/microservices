package com.awd.candidature.service;

import com.awd.candidature.dto.ApplicationRequest;
import com.awd.candidature.dto.ApplicationResponse;
import com.awd.candidature.dto.Candidate;
import com.awd.candidature.dto.EnrichedApplicationResponse;
import com.awd.candidature.dto.JobDto;
import com.awd.candidature.entity.Application;
import com.awd.candidature.exception.BadRequestException;
import com.awd.candidature.exception.ConflictException;
import com.awd.candidature.exception.ResourceNotFoundException;
import com.awd.candidature.feignClient.CandidatClient;
import com.awd.candidature.feignClient.JobClient;
import com.awd.candidature.repository.ApplicationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@Transactional
public class ApplicationService {

    private final ApplicationRepository applicationRepository;
    private final CandidatClient candidatClient;
    private final JobClient jobClient;

    public ApplicationService(ApplicationRepository applicationRepository,
                              CandidatClient candidatClient,
                              JobClient jobClient) {
        this.applicationRepository = applicationRepository;
        this.candidatClient = candidatClient;
        this.jobClient = jobClient;
    }

    @Transactional(readOnly = true)
    public List<ApplicationResponse> findAll(Long candidateId, Long jobId) {
        List<Application> applications;
        if (candidateId != null && jobId != null) {
            applications = applicationRepository.findByCandidateIdAndJobId(candidateId, jobId);
        } else if (candidateId != null) {
            applications = applicationRepository.findByCandidateId(candidateId);
        } else if (jobId != null) {
            applications = applicationRepository.findByJobId(jobId);
        } else {
            applications = applicationRepository.findAll();
        }
        return applications.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public EnrichedApplicationResponse findByIdEnriched(Long id) {
        Application app = getApplication(id);
        Candidate candidate = candidatClient.findById(app.getCandidateId());
        JobDto job = jobClient.findById(app.getJobId());
        return new EnrichedApplicationResponse(
                app.getId(),
                app.getMotivation(),
                app.getApplicationDate(),
                candidate,
                job
        );
    }

    public ApplicationResponse create(ApplicationRequest request) {
        // 1. Le candidat doit exister (404 sinon via FeignException.NotFound)
        candidatClient.findById(request.candidateId());

        // 2. L'offre doit exister (404 sinon via FeignException.NotFound)
        JobDto job = jobClient.findById(request.jobId());

        // 3. L'offre doit être disponible
        if (!job.available()) {
            throw new ConflictException("Job with id " + request.jobId() + " is not available");
        }

        // 4. Un candidat ne peut postuler qu'une seule fois à la même offre
        if (applicationRepository.existsByCandidateIdAndJobId(request.candidateId(), request.jobId())) {
            throw new ConflictException("Candidate " + request.candidateId()
                    + " has already applied to job " + request.jobId());
        }

        // 5. La date de candidature ne doit pas être dans le futur
        LocalDate date = request.applicationDate() != null ? request.applicationDate() : LocalDate.now();
        if (date.isAfter(LocalDate.now())) {
            throw new BadRequestException("applicationDate cannot be in the future");
        }

        Application application = new Application();
        application.setCandidateId(request.candidateId());
        application.setJobId(request.jobId());
        application.setMotivation(request.motivation());
        application.setApplicationDate(date);

        return toResponse(applicationRepository.save(application));
    }

    public ApplicationResponse update(Long id, String motivation, LocalDate applicationDate) {
        Application application = getApplication(id);
        if (motivation != null) {
            if (motivation.isBlank()) {
                throw new BadRequestException("motivation must not be blank");
            }
            application.setMotivation(motivation);
        }
        if (applicationDate != null) {
            if (applicationDate.isAfter(LocalDate.now())) {
                throw new BadRequestException("applicationDate cannot be in the future");
            }
            application.setApplicationDate(applicationDate);
        }
        return toResponse(applicationRepository.save(application));
    }

    public void delete(Long id) {
        Application application = getApplication(id);
        applicationRepository.delete(application);
    }

    private Application getApplication(Long id) {
        return applicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Application with id " + id + " not found"));
    }

    private ApplicationResponse toResponse(Application app) {
        return new ApplicationResponse(
                app.getId(),
                app.getCandidateId(),
                app.getJobId(),
                app.getMotivation(),
                app.getApplicationDate()
        );
    }
}
