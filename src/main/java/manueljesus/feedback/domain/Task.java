package manueljesus.feedback.domain;

import lombok.Data;
import org.springframework.data.annotation.Id;
import java.time.Instant;

@Data
public class Task {
    @Id
    private Long id;
    private Long jobId; // Relación con el Job [cite: 2541]
    private int shardIndex;
    private String status; // PENDING, RUNNING, COMPLETED, FAILED
    private int attempts = 0; // Para el requisito RF5: Reintentos [cite: 2520]
    private Instant startedAt;
    private Instant finishedAt;
    private String errorMessage;

    // Enumeración de estados sugeridos:
    public enum Status {
        PENDING, RUNNING, COMPLETED, FAILED
    }
}