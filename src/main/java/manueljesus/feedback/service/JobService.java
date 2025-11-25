package manueljesus.feedback.service;

import manueljesus.feedback.domain.Job;
import manueljesus.feedback.domain.Result;
import manueljesus.feedback.domain.Task;
import manueljesus.feedback.repository.JobRepository;
import manueljesus.feedback.repository.TaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.stream.IntStream;

@Service
public class JobService {

    private final JobRepository jobRepository;
    private final TaskRepository taskRepository;
    private final TaskService taskService; // Inyectamos el servicio asíncrono

    public JobService(JobRepository jobRepository, TaskRepository taskRepository, TaskService taskService) {
        this.jobRepository = jobRepository;
        this.taskRepository = taskRepository;
        this.taskService = taskService;
    }

    /**
     * RF1. Crea el Job y sus Tasks asociadas, y lanza el procesamiento.
     * Esta operación es transaccional para asegurar que si falla la creación de tasks,
     * el Job no se persiste (atomicidad).
     */
    // Transacción de escritura: Guarda el Job y todas sus Tasks iniciales
    @Transactional
    public Job createJobAndLaunch(Job job) {
        int numberOfShards = 3; // Simulación: dividimos el dataset en 3 tareas (shards)
        job.setStatus(Job.Status.PENDING.name());
        job.setTotalTasks(numberOfShards);
        Job savedJob = jobRepository.save(job);

        // 1. Crear Tasks hijas (PENDING)
        IntStream.range(0, numberOfShards).forEach(i -> {
            Task task = new Task();
            task.setJobId(savedJob.getId());
            task.setShardIndex(i);
            task.setStatus(Task.Status.PENDING.name());
            taskRepository.save(task);
        });

        // 2. Lanzar procesamiento de forma asíncrona (no bloquea el hilo principal del controlador)
        launchProcessing(savedJob.getId());

        return savedJob;
    }

    /**
     * RF2. Orquestación concurrente (Fan-out/Fan-in)
     */
    // Transacción REQUIRES_NEW para auditoría (no implementada aquí, es para el aspecto),
    // pero la orquestación principal no necesita ser @Transactional.
    public void launchProcessing(Long jobId) {
        // En un hilo aparte: cambiar estado a RUNNING
        jobRepository.findById(jobId).ifPresent(job -> {
            job.setStatus(Job.Status.RUNNING.name());
            jobRepository.save(job);

            // 1. Obtener todas las tareas hijas PENDING
            Iterable<Task> tasks = taskRepository.findAll();
            List<CompletableFuture<Result>> futures = new ArrayList<>();

            // 2. Fan-out: Ejecutar cada tarea de forma asíncrona (TaskService con @Async)
            tasks.forEach(task -> {
                futures.add(taskService.analyzeShard(task));
            });

            // 3. Fan-in: Agregar con CompletableFuture.allOf(...)
            CompletableFuture<Void> allOf = CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));

            // Manejar la finalización del Job (actualizar el estado y contadores)
            allOf.whenComplete((v, exception) -> {
                // Esta lógica se ejecuta cuando todas las tareas terminan (éxito, fallo o cancelación)
                updateJobFinalStatus(jobId, futures);
            });
        });
    }

    /**
     * Lógica que se ejecuta al finalizar todas las tareas (callback del Fan-in)
     */
    private void updateJobFinalStatus(Long jobId, List<CompletableFuture<Result>> futures) {
        jobRepository.findById(jobId).ifPresent(job -> {
            long successful = 0;
            long failed = 0;

            // Recoger resultados y contar éxitos/fallos (Parte de la agregación de resultados)
            for (CompletableFuture<Result> future : futures) {
                try {
                    // Si future.get() lanza ExecutionException, significa que la tarea falló
                    future.get();
                    successful++;
                } catch (InterruptedException | ExecutionException e) {
                    // Tarea fallida (o cancelada, pero para fines de este contador es una no-finalización exitosa)
                    failed++;
                }
            }

            job.setCompletedTasks((int) successful);
            job.setFailedTasks((int) failed);

            // 4. Actualizar estado final (COMPLETED/PARTIAL_SUCCESS/FAILED)
            if (job.isCancelled()) {
                job.setStatus(Job.Status.CANCELLED.name());
            } else if (failed == 0) {
                job.setStatus(Job.Status.COMPLETED.name());
            } else if (successful > 0) {
                job.setStatus(Job.Status.PARTIAL_SUCCESS.name());
            } else {
                job.setStatus(Job.Status.FAILED.name());
            }

            jobRepository.save(job);
        });
    }

    // Métodos de consulta (RF3 y RF4)
    @Transactional(readOnly = true) // Transacción de solo lectura para optimización
    public Optional<Job> findJobById(Long id) {
        return jobRepository.findById(id);
    }

    @Transactional(readOnly = true)
    public Page<Result> findResultsByJobId(Long jobId, Pageable pageable) {
        // Esto requeriría un método en ResultRepository para buscar por jobId y paginación (ej. findByJobId(Long jobId, Pageable pageable))
        // Dado que CrudRepository solo ofrece findAll(), usaré un método simulado por ahora, pero la interfaz debe ser ajustada.
        // Requisito: Paginación de resultados (Spring Data Pageable)
        return Page.empty(pageable);
    }
}