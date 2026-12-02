package com.deploymentcontrol.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

class OtelEnvironmentPostProcessorTest {

    private static final String EXPORT_ENABLED = "management.tracing.export.otlp.enabled";

    private final OtelEnvironmentPostProcessor processor = new OtelEnvironmentPostProcessor();

    @Test
    void sinEndpointDesactivaLaExportacionDeTrazas() {
        MockEnvironment environment = new MockEnvironment();

        processor.postProcessEnvironment(environment, null);

        assertThat(environment.getProperty(EXPORT_ENABLED)).isEqualTo("false");
    }

    @Test
    void conEndpointNoModificaLaConfiguracion() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("OTEL_EXPORTER_OTLP_ENDPOINT", "http://alloy:4318");

        processor.postProcessEnvironment(environment, null);

        assertThat(environment.getProperty(EXPORT_ENABLED)).isNull();
    }

    @Test
    void unaConfiguracionExplicitaTienePrioridad() {
        MockEnvironment environment = new MockEnvironment().withProperty(EXPORT_ENABLED, "true");

        processor.postProcessEnvironment(environment, null);

        assertThat(environment.getProperty(EXPORT_ENABLED)).isEqualTo("true");
    }
}
