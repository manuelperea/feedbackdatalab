package manueljesus.feedback.domain;

import lombok.Data;
import org.springframework.data.annotation.Id;
import java.time.Instant;

@Data
public class Job {
    @Id
    private Long id; // Identificador único del Job
    private Instant createdAt = Instant.now();
    private String status; // PENDING, RUNNING, COMPLETED, FAILED, etc.
    private int totalTasks;
    private int completedTasks = 0;
    private int failedTasks = 0;
    private String paramsJson; // Parámetros y URL/CSV del dataset
    private boolean cancelled = false; // Flag para RF7: Cancelación [cite: 2522]

    // Enumeración de estados sugeridos:
    public enum Status {
        PENDING, RUNNING, PARTIAL_SUCCESS, FAILED, COMPLETED, CANCELLED
    }
}
