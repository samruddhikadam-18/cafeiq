package com.cafeiq.controller;

import com.cafeiq.model.Feedback;
import com.cafeiq.model.FeedbackSource;
import com.cafeiq.service.FeedbackService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/feedback")
public class FeedbackController {
    private final FeedbackService feedbackService;

    public FeedbackController(FeedbackService feedbackService) {
        this.feedbackService = feedbackService;
    }

    public record FeedbackRequest(Long visitId, int rating, String comment, FeedbackSource source) {}

    @GetMapping
    public List<Feedback> listAll() {
        return feedbackService.listAll();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Feedback submit(@RequestBody FeedbackRequest req, HttpServletRequest httpReq) {
        Long staffUserId = (Long) httpReq.getAttribute("staffUserId");
        return feedbackService.submit(req.visitId(), req.rating(), req.comment(), req.source(), staffUserId);
    }
}
