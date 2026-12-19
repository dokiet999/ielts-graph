package com.ielts.backend.controller;

import com.ielts.backend.common.BaseResponse;
import com.ielts.backend.dto.response.SubmissionAudioResponse;
import com.ielts.backend.dto.response.SubmissionDetailResponse;
import com.ielts.backend.dto.response.SubmissionResponse;
import com.ielts.backend.dto.response.SubmissionReviewResponse;
import com.ielts.backend.dto.response.SubmissionSummaryResponse;
import com.ielts.backend.service.SubmissionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/submissions")
@RequiredArgsConstructor
@Tag(name = "Submissions", description = "View submission results and detailed reviews with transcript")
public class SubmissionController {

    private final SubmissionService submissionService;

    @GetMapping("/me")
    @Operation(summary = "All submissions of the current user, newest first")
    public BaseResponse<List<SubmissionSummaryResponse>> getMySubmissions(@AuthenticationPrincipal UserDetails principal) {
        return BaseResponse.ofSuccess(submissionService.getMySubmissions(principal.getUsername()));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get submission details by ID")
    public BaseResponse<SubmissionResponse> getSubmissionDetail(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails principal) {
        return BaseResponse.ofSuccess(submissionService.getSubmissionDetail(id, principal.getUsername()));
    }

    @GetMapping("/{id}/review")
    @Operation(summary = "Review submission with audio, transcript, and detailed question explanations")
    public BaseResponse<SubmissionReviewResponse> getSubmissionReview(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails principal) {
        return BaseResponse.ofSuccess(submissionService.getSubmissionReview(id, principal.getUsername()));
    }

    @GetMapping("/{id}/detail")
    @Operation(summary = "Submission result with the learner's answers and the exercise including correct options and explanations")
    public BaseResponse<SubmissionDetailResponse> getSubmissionResult(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails principal) {
        return BaseResponse.ofSuccess(submissionService.getSubmissionResult(id, principal.getUsername()));
    }

    @GetMapping("/{id}/audio")
    @Operation(summary = "Get a short-lived presigned playback URL for archived Final Test Speaking audio")
    public BaseResponse<SubmissionAudioResponse> getSubmissionAudio(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails principal) {
        return BaseResponse.ofSuccess(submissionService.getSubmissionAudio(id, principal.getUsername()));
    }

    @PostMapping("/{id}/retry-grading")
    @Operation(summary = "Re-queue a FAILED Writing or Speaking submission for AI grading without losing saved essay/audio")
    public BaseResponse<SubmissionDetailResponse> retryGrading(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails principal) {
        return BaseResponse.ofSuccess(submissionService.retryGrading(id, principal.getUsername()));
    }
}
