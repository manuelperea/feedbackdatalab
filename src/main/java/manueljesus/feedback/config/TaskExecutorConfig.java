package manueljesus.feedback.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

// 1. Habilita la capacidad de ejecutar métodos con @Async
@EnableAsync
@Configuration
public class TaskExecutorConfig {

    // 2. Inyecta los valores desde application.yml/properties
    @Value("${datalab.executor.tasks.core-pool-size:5}") // Con valor por defecto
    private int corePoolSize;

    @Value("${datalab.executor.tasks.max-pool-size:10}")
    private int maxPoolSize;

    @Value("${datalab.executor.tasks.queue-capacity:20}")
    private int queueCapacity;

    @Value("${datalab.executor.tasks.keep-alive-seconds:60}")
    private int keepAliveSeconds;

    // 3. Define el Bean Executor
    @Bean(name = "taskExecutor") // Nombre del Bean que se inyectará al usar @Async
    public Executor taskExecutor() {
        // Configuramos el Pool de Hilos
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();

        executor.setCorePoolSize(corePoolSize);
        executor.setMaxPoolSize(maxPoolSize);
        executor.setQueueCapacity(queueCapacity);
        executor.setKeepAliveSeconds(keepAliveSeconds);

        // Asignamos un prefijo para depuración (auditoría)
        executor.setThreadNamePrefix("DataLab-Task-");

        // Definimos la política de rechazo (ej. usar el hilo llamador)
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());

        executor.initialize();
        return executor;
    }
}