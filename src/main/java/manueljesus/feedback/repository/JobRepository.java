package manueljesus.feedback.repository;

import manueljesus.feedback.domain.Job;
import org.springframework.data.repository.CrudRepository;

public interface JobRepository extends CrudRepository<Job, Long> {
}