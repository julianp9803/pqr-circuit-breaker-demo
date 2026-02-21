package com.fondopensiones.pqr.controller;

import com.fondopensiones.pqr.model.NotificacionResponse;
import com.fondopensiones.pqr.model.PQRRequest;
import com.fondopensiones.pqr.service.ColaReintentosService;
import com.fondopensiones.pqr.service.MetricasService;
import com.fondopensiones.pqr.service.NotificacionPQRService;
import com.fondopensiones.pqr.service.SimuladorServicioSFC;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * Controlador REST para gestión de PQRs
 * Expone endpoints para testing con Postman
 */
@RestController
@RequestMapping("/api/pqr")
@Slf4j
public class PQRController {

    private final NotificacionPQRService notificacionService;
    private final ColaReintentosService colaReintentosService;
    private final MetricasService metricasService;
    private final SimuladorServicioSFC simuladorSFC;
    private final CircuitBreakerRegistry circuitBreakerRegistry;

    public PQRController(
            NotificacionPQRService notificacionService,
            ColaReintentosService colaReintentosService,
            MetricasService metricasService,
            SimuladorServicioSFC simuladorSFC,
            CircuitBreakerRegistry circuitBreakerRegistry) {
        this.notificacionService = notificacionService;
        this.colaReintentosService = colaReintentosService;
        this.metricasService = metricasService;
        this.simuladorSFC = simuladorSFC;
        this.circuitBreakerRegistry = circuitBreakerRegistry;
    }

    /**
     * Endpoint principal: Notificar PQR CON Circuit Breaker
     * POST http://localhost:8080/api/pqr/notificar
     */
    @PostMapping("/notificar")
    public ResponseEntity<NotificacionResponse> notificarPQR(@RequestBody PQRRequest pqrRequest) {
        log.info("📨 Recibida solicitud de notificación para PQR: {}", pqrRequest.getId());
        NotificacionResponse response = notificacionService.notificarPQR(pqrRequest);
        return ResponseEntity.ok(response);
    }

    /**
     * Endpoint de control: Notificar SIN Circuit Breaker (solo para testing)
     * POST http://localhost:8080/api/pqr/notificar-sin-proteccion
     */
    @PostMapping("/notificar-sin-proteccion")
    public ResponseEntity<NotificacionResponse> notificarSinProteccion(
            @RequestBody PQRRequest pqrRequest) {
        log.warn("⚠ Endpoint SIN protección invocado");
        NotificacionResponse response = notificacionService.notificarSinProteccion(pqrRequest);
        return ResponseEntity.ok(response);
    }

    /**
     * Obtener estado actual del Circuit Breaker
     * GET http://localhost:8080/api/pqr/circuit-breaker/estado
     */
    @GetMapping("/circuit-breaker/estado")
    public ResponseEntity<Map<String, Object>> obtenerEstadoCircuitBreaker() {
        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker("notificacionSFC");
        CircuitBreaker.Metrics metrics = cb.getMetrics();

        Map<String, Object> estado = new HashMap<>();
        estado.put("nombre", cb.getName());
        estado.put("estado", cb.getState().toString());

        Map<String, Object> metricas = new HashMap<>();
        metricas.put("numberOfSuccessfulCalls", metrics.getNumberOfSuccessfulCalls());
        metricas.put("numberOfFailedCalls", metrics.getNumberOfFailedCalls());
        metricas.put("numberOfNotPermittedCalls", metrics.getNumberOfNotPermittedCalls());
        metricas.put("failureRate", metrics.getFailureRate());
        metricas.put("numberOfBufferedCalls", metrics.getNumberOfBufferedCalls());
        estado.put("metricas", metricas);

        Map<String, Object> configuracion = new HashMap<>();
        configuracion.put("failureRateThreshold",
                cb.getCircuitBreakerConfig().getFailureRateThreshold());
        configuracion.put("slidingWindowSize",
                cb.getCircuitBreakerConfig().getSlidingWindowSize());
        configuracion.put("waitDurationInOpenState", "10s");
        configuracion.put("permittedNumberOfCallsInHalfOpenState",
                cb.getCircuitBreakerConfig().getPermittedNumberOfCallsInHalfOpenState());
        estado.put("configuracion", configuracion);

        return ResponseEntity.ok(estado);
    }

    /**
     * Obtener métricas del sistema
     * GET http://localhost:8080/api/pqr/metricas
     */
    @GetMapping("/metricas")
    public ResponseEntity<Map<String, Object>> obtenerMetricas() {
        Map<String, Object> metricas = new HashMap<>();
        metricas.put("llamadasExitosas", metricasService.getLlamadasExitosas().get());
        metricas.put("llamadasFallidas", metricasService.getLlamadasFallidas().get());
        metricas.put("totalLlamadas", metricasService.obtenerTotalLlamadas());
        metricas.put("ejecucionesFallback", metricasService.getEjecucionesFallback().get());
        metricas.put("tiempoPromedioRespuesta", metricasService.obtenerTiempoPromedioRespuesta());
        metricas.put("tasaExito", metricasService.obtenerTasaExito());
        metricas.put("tamanoColaReintentos", colaReintentosService.tamanoCola());

        return ResponseEntity.ok(metricas);
    }

    /**
     * Resetear métricas
     * POST http://localhost:8080/api/pqr/metricas/reset
     */
    @PostMapping("/metricas/reset")
    public ResponseEntity<String> resetearMetricas() {
        metricasService.resetear();
        colaReintentosService.limpiar();
        simuladorSFC.resetearContador();
        return ResponseEntity.ok("✓ Métricas reseteadas exitosamente");
    }

    /**
     * Forzar transición del Circuit Breaker (para testing)
     * POST http://localhost:8080/api/pqr/circuit-breaker/transicion/{estado}
     * Estados: CLOSED, OPEN, HALF_OPEN, DISABLED, FORCED_OPEN
     */
    @PostMapping("/circuit-breaker/transicion/{estado}")
    public ResponseEntity<String> forzarTransicion(@PathVariable String estado) {
        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker("notificacionSFC");

        switch (estado.toUpperCase()) {
            case "CLOSED":
                cb.transitionToClosedState();
                break;
            case "OPEN":
                cb.transitionToOpenState();
                break;
            case "HALF_OPEN":
                cb.transitionToHalfOpenState();
                break;
            case "DISABLED":
                cb.transitionToDisabledState();
                break;
            case "FORCED_OPEN":
                cb.transitionToForcedOpenState();
                break;
            default:
                return ResponseEntity.badRequest().body("Estado no válido");
        }

        return ResponseEntity.ok("✓ Circuit Breaker transicionado a: " + estado);
    }

    /**
     * Cambiar modo de simulación del servicio SFC
     * POST http://localhost:8080/api/pqr/simulador/modo/{modo}
     * Modos: NORMAL, LENTO, FALLA, INTERMITENTE, TIMEOUT
     */
    @PostMapping("/simulador/modo/{modo}")
    public ResponseEntity<Map<String, String>> cambiarModoSimulador(@PathVariable String modo) {
        try {
            SimuladorServicioSFC.ModoSimulacion nuevoModo =
                    SimuladorServicioSFC.ModoSimulacion.valueOf(modo.toUpperCase());

            simuladorSFC.cambiarModo(nuevoModo);

            Map<String, String> response = new HashMap<>();
            response.put("mensaje", "✓ Modo de simulación cambiado");
            response.put("modoActual", nuevoModo.name());
            response.put("descripcion", nuevoModo.getDescripcion());

            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException e) {
            Map<String, String> error = new HashMap<>();
            error.put("error", "Modo no válido");
            error.put("modosDisponibles", "NORMAL, LENTO, FALLA, INTERMITENTE, TIMEOUT");
            return ResponseEntity.badRequest().body(error);
        }
    }

    /**
     * Obtener modo actual del simulador
     * GET http://localhost:8080/api/pqr/simulador/modo
     */
    @GetMapping("/simulador/modo")
    public ResponseEntity<Map<String, String>> obtenerModoSimulador() {
        SimuladorServicioSFC.ModoSimulacion modoActual = simuladorSFC.obtenerModoActual();

        Map<String, String> response = new HashMap<>();
        response.put("modoActual", modoActual.name());
        response.put("descripcion", modoActual.getDescripcion());

        return ResponseEntity.ok(response);
    }
}