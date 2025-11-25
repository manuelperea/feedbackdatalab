package manueljesus.feedback.service;

import manueljesus.feedback.domain.Job;
import manueljesus.feedback.domain.Result;
import manueljesus.feedback.domain.Task;
import manueljesus.feedback.repository.JobRepository;
import manueljesus.feedback.repository.ResultRepository;
import manueljesus.feedback.repository.TaskRepository;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

@Service
public class TaskService {

    private final TaskRepository taskRepository;
    private final ResultRepository resultRepository;
    private final JobRepository jobRepository;
    // Necesitamos JobRepository para consultar el flag de cancelación

    public TaskService(TaskRepository taskRepository, ResultRepository resultRepository, JobRepository jobRepository) {
        this.taskRepository = taskRepository;
        this.resultRepository = resultRepository;
        this.jobRepository = jobRepository;
    }

    /**
     * Ejecuta el análisis de un fragmento (shard) de datos de manera asíncrona.
     * @param task La tarea a ejecutar.
     * @return Un CompletableFuture que contendrá el resultado del análisis (Result).
     */
    // @Async utilizará el Bean 'taskExecutor' que definimos en la configuración.
    // CompletableFuture es esencial para orquestar la espera por los resultados (fan-out/fan-in).
    @Async("taskExecutor")
    // Transacción de escritura para guardar estado, reintentos y resultado.
    @Transactional
    public CompletableFuture<Result> analyzeShard(Task task) {
        Optional<Job> jobOptional = jobRepository.findById(task.getJobId());
        if (jobOptional.isEmpty()) {
            // Manejo de error, aunque no debería pasar en el flujo normal
            return CompletableFuture.completedFuture(null);
        }
        Job job = jobOptional.get();

        // 1. Marcar la tarea como RUNNING y registrar inicio
        task.setStatus(Task.Status.RUNNING.name());
        task.setStartedAt(Instant.now());
        task.setAttempts(task.getAttempts() + 1); // Incrementamos el contador de intentos
        taskRepository.save(task);

        Result result = null;
        try {
            // SIMULACIÓN DE PROCESAMIENTO
            // Esta simulación debe incluir la comprobación periódica del flag de cancelación (RF7).
            Thread.sleep(1000); // Simula 1 segundo de trabajo

            // **Comprobación de Cancelación (RF7):**
            if (job.isCancelled()) {
                throw new InterruptedException("Job was cancelled by user.");
            }

            // Simular que el análisis fue exitoso.
            String payload = String.format("{\"shardIndex\": %d, \"recordsProcessed\": 100, \"timeMs\": 1000}", task.getShardIndex());

            // 2. Crear y persistir el resultado
            result = new Result();
            result.setJobId(task.getJobId());
            result.setShardIndex(task.getShardIndex());
            result.setPayloadJson(payload);
            resultRepository.save(result);

            // 3. Marcar la tarea como COMPLETED y registrar finalización
            task.setStatus(Task.Status.COMPLETED.name());

        } catch (InterruptedException e) {
            // La cancelación se maneja como una terminación limpia de la tarea (no FAILED)
            task.setStatus(Task.Status.COMPLETED.name());
            task.setErrorMessage("Cancelled by Job flag.");
        } catch (Exception e) {
            // 3. Marcar la tarea como FAILED (el RetryAspect manejará los reintentos)
            task.setStatus(Task.Status.FAILED.name());
            task.setErrorMessage(e.getMessage());
            // Si es un error transitorio, el aspecto lo reintentará
        } finally {
            task.setFinishedAt(Instant.now());
            taskRepository.save(task);
        }

        return CompletableFuture.completedFuture(result);
    }
}