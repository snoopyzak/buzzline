package io.github.snoopyzak.buzzline.quiz;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface QuizRepository extends JpaRepository<Quiz, UUID> {

    @Query("""
            select new io.github.snoopyzak.buzzline.quiz.QuizDtos$Summary(
                q.id, q.title, q.description, q.emoji, size(q.questions), q.ownerId is null, q.updatedAt)
            from Quiz q where q.ownerId = :owner order by q.updatedAt desc""")
    List<QuizDtos.Summary> summariesOwnedBy(UUID owner);

    @Query("""
            select new io.github.snoopyzak.buzzline.quiz.QuizDtos$Summary(
                q.id, q.title, q.description, q.emoji, size(q.questions), true, q.updatedAt)
            from Quiz q where q.ownerId is null order by q.title""")
    List<QuizDtos.Summary> librarySummaries();
}
