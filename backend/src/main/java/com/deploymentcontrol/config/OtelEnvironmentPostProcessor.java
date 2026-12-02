package com.deploymentcontrol.config;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.util.StringUtils;

import java.util.Map;

/**
 * Desactiva la exportación OTLP de trazas salvo que exista OTEL_EXPORTER_OTLP_ENDPOINT.
 * La propiedad se agrega con la prioridad más baja, así que cualquier configuración explícita la reemplaza.
 */
public class OtelEnvironmentPostProcessor implements EnvironmentPostProcessor {

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        if (!StringUtils.hasText(environment.getProperty("OTEL_EXPORTER_OTLP_ENDPOINT"))) {
            environment.getPropertySources().addLast(new MapPropertySource(
                    "otelTracesDisabled", Map.of("management.tracing.export.otlp.enabled", "false")));
        }
    }
}
