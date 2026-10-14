package com.monitoring.metric.collector;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Slf4j
@Component
public class ScriptExecutor {

    private final int timeoutSec;

    public ScriptExecutor(@Value("${monitoring.collector.script-timeout-sec:8}") int timeoutSec) {
        this.timeoutSec = timeoutSec;
    }

    public ExecutionResult execute(String script) {
        long start = System.currentTimeMillis();
        Process process = null;
        try {
            ProcessBuilder pb = new ProcessBuilder("bash", "-c", script);
            pb.redirectErrorStream(true);
            process = pb.start();

            boolean finished = process.waitFor(timeoutSec, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                return ExecutionResult.fail("Timeout after " + timeoutSec + "s",
                        System.currentTimeMillis() - start);
            }

            String output;
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                output = reader.lines().collect(Collectors.joining("\n"));
            }

            int exitCode = process.exitValue();
            if (exitCode != 0) {
                return ExecutionResult.fail("Exit code " + exitCode + ": " + output,
                        System.currentTimeMillis() - start);
            }

            return ExecutionResult.ok(output, System.currentTimeMillis() - start);
        } catch (Exception e) {
            log.warn("Script execution failed: {}", e.getMessage());
            if (process != null) {
                process.destroyForcibly();
            }
            return ExecutionResult.fail(e.getMessage(), System.currentTimeMillis() - start);
        }
    }

    public record ExecutionResult(boolean success, String output, String error, long executionMs) {
        public static ExecutionResult ok(String output, long ms) {
            return new ExecutionResult(true, output, null, ms);
        }
        public static ExecutionResult fail(String error, long ms) {
            return new ExecutionResult(false, null, error, ms);
        }
    }
}
