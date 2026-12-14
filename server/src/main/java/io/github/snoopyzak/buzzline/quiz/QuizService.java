package io.github.snoopyzak.buzzline.quiz;

import io.github.snoopyzak.buzzline.quiz.QuizDtos.QuizInput;
import io.github.snoopyzak.buzzline.quiz.QuizDtos.QuizView;
import io.github.snoopyzak.buzzline.quiz.QuizDtos.Summary;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class QuizService {
    private final QuizRepository quizzes;

    public QuizService(QuizRepository quizzes) {
        this.quizzes = quizzes;
    }

    @Transactional(readOnly = true)
    public List<Summary> mine(UUID owner) {
        return quizzes.summariesOwnedBy(owner);
    }

    @Transactional(readOnly = true)
    public List<Summary> library() {
        return quizzes.librarySummaries();
    }

    /** A quiz the viewer may play: their own, or one from the library. Others' quizzes look like 404s. */
    @Transactional(readOnly = true)
    public QuizView view(UUID id, UUID viewer) {
        return QuizView.of(playable(id, viewer), viewer);
    }

    @Transactional(readOnly = true)
    public Quiz playable(UUID id, UUID viewer) {
        Quiz quiz = quizzes.findById(id).orElseThrow(QuizService::notFound);
        if (!quiz.isLibrary() && !quiz.getOwnerId().equals(viewer)) throw notFound();
        quiz.getQuestions().size(); // load while the transaction is open
        return quiz;
    }

    @Transactional
    public QuizView create(UUID owner, QuizInput input) {
        Quiz quiz = new Quiz(owner);
        apply(quiz, input);
        return QuizView.of(quizzes.save(quiz), owner);
    }

    @Transactional
    public QuizView replace(UUID id, UUID owner, QuizInput input) {
        Quiz quiz = owned(id, owner);
        apply(quiz, input);
        return QuizView.of(quiz, owner);
    }

    @Transactional
    public void delete(UUID id, UUID owner) {
        quizzes.delete(owned(id, owner));
    }

    /** Copies a library quiz (or one of your own) into your quizzes so you can edit it. */
    @Transactional
    public QuizView copy(UUID id, UUID owner) {
        Quiz source = playable(id, owner);
        Quiz copy = new Quiz(owner);
        copy.update(source.isLibrary() ? source.getTitle() : source.getTitle() + " (copy)",
                source.getDescription(), source.getEmoji(),
                source.getQuestions().stream()
                        .map(q -> new Question(q.getText(), q.getChoices(), q.getCorrectIndex(), q.getTimeLimit()))
                        .toList());
        return QuizView.of(quizzes.save(copy), owner);
    }

    private Quiz owned(UUID id, UUID owner) {
        Quiz quiz = quizzes.findById(id).orElseThrow(QuizService::notFound);
        if (!owner.equals(quiz.getOwnerId())) throw notFound();
        return quiz;
    }

    private static void apply(Quiz quiz, QuizInput input) {
        List<Question> questions = input.questions().stream().map(q -> {
            if (q.correctIndex() >= q.choices().size()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "The correct answer must be one of the choices: \"" + q.text() + "\"");
            }
            return new Question(q.text().trim(), q.choices().stream().map(String::trim).toList(),
                    q.correctIndex(), q.timeLimit());
        }).toList();
        quiz.update(input.title().trim(), input.description() == null ? "" : input.description().trim(),
                input.emoji().trim(), questions);
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Quiz not found");
    }
}
