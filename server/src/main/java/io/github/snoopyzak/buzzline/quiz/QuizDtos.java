package io.github.snoopyzak.buzzline.quiz;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class QuizDtos {
    private QuizDtos() {}

    public record Summary(UUID id, String title, String description, String emoji, int questionCount,
                          boolean library, Instant updatedAt) {}

    public record QuestionView(String text, List<String> choices, int correctIndex, int timeLimit) {
        static QuestionView of(Question q) {
            return new QuestionView(q.getText(), q.getChoices(), q.getCorrectIndex(), q.getTimeLimit());
        }
    }

    public record QuizView(UUID id, String title, String description, String emoji, boolean library,
                           boolean mine, List<QuestionView> questions) {
        static QuizView of(Quiz q, UUID viewer) {
            return new QuizView(q.getId(), q.getTitle(), q.getDescription(), q.getEmoji(), q.isLibrary(),
                    viewer != null && viewer.equals(q.getOwnerId()),
                    q.getQuestions().stream().map(QuestionView::of).toList());
        }
    }

    public record QuestionInput(
            @NotBlank @Size(max = 200) String text,
            @NotNull @Size(min = 2, max = 4) List<@NotBlank @Size(max = 80) String> choices,
            @Min(0) @Max(3) int correctIndex,
            @Min(5) @Max(120) int timeLimit) {}

    public record QuizInput(
            @NotBlank @Size(max = 80) String title,
            @Size(max = 200) String description,
            @NotBlank @Size(max = 16) String emoji,
            @NotEmpty @Size(max = 50) List<@Valid QuestionInput> questions) {}

}
