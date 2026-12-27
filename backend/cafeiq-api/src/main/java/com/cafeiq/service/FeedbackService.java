package com.cafeiq.service;

import com.cafeiq.model.*;
import com.cafeiq.repository.FeedbackRepository;
import com.cafeiq.repository.UserRepository;
import com.cafeiq.repository.VisitRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;

@Service
public class FeedbackService {
    private final FeedbackRepository feedbackRepo;
    private final VisitRepository visitRepo;
    private final UserRepository userRepo;

    public FeedbackService(FeedbackRepository feedbackRepo, VisitRepository visitRepo, UserRepository userRepo) {
        this.feedbackRepo = feedbackRepo;
        this.visitRepo = visitRepo;
        this.userRepo = userRepo;
    }

    @Transactional
    public Feedback submit(Long visitId, int rating, String comment, FeedbackSource source, Long recordedByUserId) {
        if (rating < 1 || rating > 5) {
            throw new IllegalArgumentException("Rating must be between 1 and 5.");
        }
        Visit visit = visitRepo.findById(visitId)
                .orElseThrow(() -> new NoSuchElementException("Visit not found: " + visitId));
        Feedback fb = new Feedback();
        fb.setVisit(visit);
        fb.setRating(rating);
        fb.setComment(comment);
        fb.setSource(source != null ? source : FeedbackSource.CUSTOMER_APP);
        fb.setSentiment(classifySentiment(rating, comment));
        if (recordedByUserId != null) {
            userRepo.findById(recordedByUserId).ifPresent(fb::setRecordedBy);
        }
        return feedbackRepo.save(fb);
    }

    public List<Feedback> listAll() {
        return feedbackRepo.findAllByOrderByCreatedAtDesc();
    }

    private Sentiment classifySentiment(int rating, String comment) {
        String text = comment != null ? comment.toLowerCase() : "";
        boolean negWord = text.contains("bad") || text.contains("slow") || text.contains("cold")
                || text.contains("late") || text.contains("delay") || text.contains("worst") || text.contains("rude");
        boolean posWord = text.contains("great") || text.contains("amazing") || text.contains("love")
                || text.contains("delicious") || text.contains("fast") || text.contains("best") || text.contains("good");
        if (rating >= 4 && !negWord) return Sentiment.POSITIVE;
        if (rating <= 2 || negWord) return Sentiment.NEGATIVE;
        if (posWord) return Sentiment.POSITIVE;
        return Sentiment.NEUTRAL;
    }
}
