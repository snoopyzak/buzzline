package io.github.snoopyzak.buzzline.quiz;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "quizzes")
public class Quiz {
    @Id
    private UUID id;
    /** Null for quizzes in the built-in library. */
    private UUID ownerId;
    private String title;
    private String description;
    private String emoji;
    @Column(name = "is_public")
    private boolean shared;
    private Instant createdAt;
    private Instant updatedAt;

    @OneToMany(mappedBy = "quiz", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position")
    private List<Question> questions = new ArrayList<>();

    protected Quiz() {}

    public Quiz(UUID ownerId) {
        this.id = UUID.randomUUID();
        this.ownerId = ownerId;
        this.createdAt = Instant.now();
        this.updatedAt = createdAt;
    }

    public void update(String title, String description, String emoji, List<Question> newQuestions) {
        this.title = title;
        this.description = description;
        this.emoji = emoji;
        this.updatedAt = Instant.now();
        questions.clear();
        for (int i = 0; i < newQuestions.size(); i++) {
            Question q = newQuestions.get(i);
            q.attach(this, i);
            questions.add(q);
        }
    }

    public boolean isLibrary() { return ownerId == null; }
    public UUID getId() { return id; }
    public UUID getOwnerId() { return ownerId; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getEmoji() { return emoji; }
    public boolean isShared() { return shared; }
    public Instant getUpdatedAt() { return updatedAt; }
    public List<Question> getQuestions() { return questions; }
}
