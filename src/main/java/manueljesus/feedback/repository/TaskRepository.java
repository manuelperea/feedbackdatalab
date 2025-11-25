package manueljesus.feedback.repository;

import manueljesus.feedback.domain.Task;
import org.springframework.data.repository.CrudRepository;

public interface TaskRepository extends CrudRepository<Task, Long> {
}