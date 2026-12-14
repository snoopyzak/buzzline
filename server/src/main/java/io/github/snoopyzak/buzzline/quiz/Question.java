package io.github.snoopyzak.buzzline.quiz;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "questions")
public class Question {
    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "quiz_id")
    private Quiz quiz;

    private int position;
    private String text;
    private String[] choices; // PostgreSQL text[]
    private int correctIndex;
    private int timeLimit;

    protected Question() {}

    public Question(String text, List<String> choices, int correctIndex, int timeLimit) {
        this.id = UUID.randomUUID();
        this.text = text;
        this.choices = choices.toArray(String[]::new);
        this.correctIndex = correctIndex;
        this.timeLimit = timeLimit;
    }

    void attach(Quiz quiz, int position) {
        this.quiz = quiz;
        this.position = position;
    }

    public String getText() { return text; }
    public List<String> getChoices() { return List.of(choices); }
    public int getCorrectIndex() { return correctIndex; }
    public int getTimeLimit() { return timeLimit; }
}
