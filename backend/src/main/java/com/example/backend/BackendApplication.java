package com.example.backend;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;

// 核心注解：标记这是SpringBoot启动类
@SpringBootApplication
// MyBatis Plus扫描Mapper接口（后续会用到）
@MapperScan("com.example.backend.mapper")
// 启用定时任务
@EnableScheduling
// 启用异步方法支持
@EnableAsync
public class BackendApplication {
    public static void main(String[] args) {
        // 在Spring启动之前，确保依赖服务可用
        ensureDependenciesAvailable();
        // 启动SpringBoot项目
        SpringApplication.run(BackendApplication.class, args);
    }

    /**
     * 检测MySQL和Redis是否可用，不可用时尝试自动启动Docker容器。
     * 这样开发环境只需运行BackendApplication即可，无需手动启动依赖服务。
     */
    private static void ensureDependenciesAvailable() {
        ensureMysqlAvailable();
        ensureRedisAvailable();
    }

    private static void ensureMysqlAvailable() {
        String host = getEnvOrDefault("DB_HOST", "localhost");
        int port = Integer.parseInt(getEnvOrDefault("DB_PORT", "13307"));

        if (isPortOpen(host, port)) {
            System.out.println("[ExamPlatform] MySQL可用 (" + host + ":" + port + ")");
            return;
        }

        System.out.println("[ExamPlatform] MySQL不可用 (" + host + ":" + port + ")，尝试自动启动...");

        if (tryStartDockerContainer("exam-mysql", port, "3306",
                "mysql:8.0",
                "-v", "exam-mysql-data:/var/lib/mysql",
                "-e", "MYSQL_ROOT_PASSWORD=" + getEnvOrDefault("DB_PASSWORD", "root123456"),
                "-e", "MYSQL_DATABASE=" + getEnvOrDefault("DB_NAME", "exam_platform"),
                "--health-cmd", "mysqladmin ping -h localhost",
                "--health-interval", "10s",
                "--health-timeout", "5s",
                "--health-retries", "5")) {
            System.out.println("[ExamPlatform] MySQL Docker容器启动成功，端口: " + port);
        } else {
            System.err.println("[ExamPlatform] 无法自动启动MySQL，请手动启动MySQL后重试。");
            System.err.println("[ExamPlatform] docker run -d --name exam-mysql -p " + port + ":3306 -e MYSQL_ROOT_PASSWORD=root123456 -e MYSQL_DATABASE=exam_platform mysql:8.0");
        }
    }

    private static void ensureRedisAvailable() {
        String host = getEnvOrDefault("REDIS_HOST", "localhost");
        int port = Integer.parseInt(getEnvOrDefault("REDIS_PORT", "16379"));

        if (isPortOpen(host, port)) {
            System.out.println("[ExamPlatform] Redis可用 (" + host + ":" + port + ")");
            return;
        }

        System.out.println("[ExamPlatform] Redis不可用 (" + host + ":" + port + ")，尝试自动启动...");

        // 尝试1: 通过Docker启动Redis容器
        if (tryStartDockerContainer("exam-redis", port, "6379", "redis:7-alpine",
                "-v", "exam-redis-data:/data")) {
            System.out.println("[ExamPlatform] Redis Docker容器启动成功，端口: " + port);
            return;
        }

        // 尝试2: 通过内嵌Redis启动（Linux/Mac可用）
        if (tryStartEmbeddedRedis(port)) {
            System.out.println("[ExamPlatform] 内嵌Redis启动成功，端口: " + port);
            return;
        }

        System.err.println("[ExamPlatform] 无法自动启动Redis，请手动启动Redis后重试。");
        System.err.println("[ExamPlatform] docker run -d --name exam-redis -p " + port + ":6379 redis:7-alpine");
    }

    /**
     * 通用Docker容器启动方法。
     * 先尝试 docker start 已有容器，再尝试 docker run 新容器。
     */
    private static boolean tryStartDockerContainer(String containerName, int hostPort, String containerPort,
                                                    String image, String... extraArgs) {
        try {
            System.out.println("[ExamPlatform] 尝试启动已有容器 " + containerName + "...");
            ProcessBuilder startPb = new ProcessBuilder("docker", "start", containerName);
            startPb.redirectErrorStream(true);
            Process startProcess = startPb.start();
            String startOutput = new String(startProcess.getInputStream().readAllBytes());
            int startExit = startProcess.waitFor();

            if (startExit == 0) {
                if (waitForPort("localhost", hostPort, 30)) {
                    return true;
                }
            }

            System.out.println("[ExamPlatform] docker start失败，尝试docker restart...");
            ProcessBuilder restartPb = new ProcessBuilder("docker", "restart", containerName);
            restartPb.redirectErrorStream(true);
            Process restartProcess = restartPb.start();
            String restartOutput = new String(restartProcess.getInputStream().readAllBytes());
            int restartExit = restartProcess.waitFor();

            if (restartExit == 0) {
                if (waitForPort("localhost", hostPort, 30)) {
                    return true;
                }
            }

            System.out.println("[ExamPlatform] docker restart也失败，移除旧容器并重建（数据卷已挂载，数据不会丢失）...");
            ProcessBuilder rmPb = new ProcessBuilder("docker", "rm", "-f", containerName);
            rmPb.redirectErrorStream(true);
            Process rmProcess = rmPb.start();
            rmProcess.getInputStream().readAllBytes();
            rmProcess.waitFor();

            System.out.println("[ExamPlatform] 尝试创建新容器 " + containerName + "...");
            ProcessBuilder runPb = new ProcessBuilder(
                "docker", "run", "-d",
                "--name", containerName,
                "-p", hostPort + ":" + containerPort
            );
            for (String arg : extraArgs) {
                runPb.command().add(arg);
            }
            runPb.command().add(image);
            runPb.redirectErrorStream(true);
            Process runProcess = runPb.start();
            String runOutput = new String(runProcess.getInputStream().readAllBytes());
            int runExit = runProcess.waitFor();

            if (runExit == 0) {
                return waitForPort("localhost", hostPort, 30);
            } else {
                System.err.println("[ExamPlatform] Docker创建容器失败: " + runOutput.trim());
            }
        } catch (IOException e) {
            System.err.println("[ExamPlatform] Docker不可用，跳过自动启动");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return false;
    }

    private static boolean tryStartEmbeddedRedis(int port) {
        try {
            Class<?> redisServerClass = Class.forName("redis.embedded.RedisServer");
            Object builder = redisServerClass.getMethod("builder").invoke(null);
            builder.getClass().getMethod("port", int.class).invoke(builder, port);
            Object redisServer = builder.getClass().getMethod("build").invoke(builder);
            redisServer.getClass().getMethod("start").invoke(redisServer);
            return waitForPort("localhost", port, 20);
        } catch (ClassNotFoundException e) {
            // embedded-redis不可用，跳过
        } catch (Exception e) {
            // 内嵌Redis启动失败，跳过
        }
        return false;
    }

    private static boolean waitForPort(String host, int port, int maxRetries) {
        try {
            for (int i = 0; i < maxRetries; i++) {
                Thread.sleep(500);
                if (isPortOpen(host, port)) {
                    return true;
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return false;
    }

    private static boolean isPortOpen(String host, int port) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), 1500);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    private static String getEnvOrDefault(String key, String defaultValue) {
        String value = System.getenv(key);
        return (value != null && !value.isEmpty()) ? value : defaultValue;
    }
}
