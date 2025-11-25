package manueljesus.feedback.domain;

import lombok.Data;
import org.springframework.data.annotation.Id;

@Data
public class Result {
    @Id
    private Long id;
    private Long jobId; // Relación con el Job [cite: 2541]
    private int shardIndex;
    private String payloadJson; // Resultado parcial en formato JSON
}