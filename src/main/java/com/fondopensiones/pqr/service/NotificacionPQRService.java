package com.fondopensiones.pqr.service;

import com.fondopensiones.pqr.exception.DatoInvalidoException;
import com.fondopensiones.pqr.model.NotificacionResponse;
import com.fondopensiones.pqr.model.PQRRequest;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * Servicio principal para notificación de PQRs a la SFC
 * Implementa el patrón Circuit Breaker usando Resilience4j
 * <p>
 * Referencias:
 * - Nygard, M. (2018). Release It! Design and Deploy Production-Ready Software.
 * - Resilience4j Contributors (2024). Resilience4j Documentation.
 * - Microsoft (2025). Circuit Breaker Pattern. Azure Architecture Center.
 */
@Service
@Slf4j
public class NotificacionPQRService {

    private final SimuladorServicioSFC simuladorSFC;
    private final ColaReintentosService colaReintentosService;
    private final MetricasService metricasService;

    public NotificacionPQRService(
            SimuladorServicioSFC simuladorSFC,
            ColaReintentosService colaReintentosService,
            MetricasService metricasService) {
        this.simuladorSFC = simuladorSFC;
        this.colaReintentosService = colaReintentosService;
        this.metricasService = metricasService;
    }

    /**
     * Método principal protegido por Circuit Breaker
     * <p>
     * Estados del Circuit Breaker según Nygard (2018):
     * - CLOSED: Funcionamiento normal, todas las llamadas pasan
     * - OPEN: Servicio no disponible, se ejecuta fallback inmediatamente
     * - HALF_OPEN: Probando recuperación del servicio con llamadas limitadas
     *
     * @param pqrRequest Datos de la PQR a notificar
     * @return NotificacionResponse con el resultado
     */
    @CircuitBreaker(name = "notificacionSFC", fallbackMethod = "notificarConFallback")
    public NotificacionResponse notificarPQR(PQRRequest pqrRequest) {
        log.info("→ Iniciando notificación de PQR {} a la SFC (CON Circuit Breaker)",
                pqrRequest.getId());

        long startTime = System.currentTimeMillis();

        try {
            // Validar datos antes de enviar
            validarDatosPQR(pqrRequest);

            // Llamar al servicio simulado de la SFC
            String numeroRadicado = simuladorSFC.enviarNotificacion(pqrRequest.getId());

            long duration = System.currentTimeMillis() - startTime;
            metricasService.registrarLlamadaExitosa(duration);

            log.info("✓ PQR {} notificada exitosamente. Radicado: {}. Tiempo: {}ms",
                    pqrRequest.getId(),
                    numeroRadicado,
                    duration);

            return NotificacionResponse.builder()
                    .idPQR(pqrRequest.getId())
                    .estado("EXITOSO")
                    .mensaje("PQR notificada exitosamente a la SFC")
                    .numeroRadicadoSFC(numeroRadicado)
                    .fechaNotificacion(LocalDateTime.now())
                    .tiempoProcesamientoMs(duration)
                    .build();

        } catch (Exception e) {
            long duration = System.currentTimeMillis() - startTime;
            metricasService.registrarLlamadaFallida(duration);

            log.error("✗ Error al notificar PQR {} a SFC: {}. Tiempo: {}ms",
                    pqrRequest.getId(),
                    e.getMessage(),
                    duration);

            // Propagar la excepción para que el Circuit Breaker la registre
            throw new RuntimeException("Error en servicio SFC: " + e.getMessage(), e);
        }
    }

    /**
     * Método fallback ejecutado cuando el Circuit Breaker está OPEN
     * <p>
     * Implementa degradación gradual (graceful degradation):
     * - Almacena la PQR en cola para reintento posterior
     * - Retorna respuesta inmediata al usuario
     * - Previene agotamiento de recursos del sistema
     * <p>
     * Este patrón es descrito por AWS (2024) y Microsoft Azure (2025)
     * como una práctica esencial para sistemas resilientes
     */
    private NotificacionResponse notificarConFallback(PQRRequest pqrRequest, Exception exception) {
        boolean circuitBreakerAbierto = exception instanceof CallNotPermittedException;

        log.warn("⚡ FALLBACK ACTIVADO para PQR {}. Razón: {} (Circuit Breaker {})",
                pqrRequest.getId(),
                exception.getClass().getSimpleName(),
                circuitBreakerAbierto ? "ABIERTO" : "ERROR");

        // Almacenar en cola para procesamiento posterior
        colaReintentosService.agregarPQR(pqrRequest);
        metricasService.registrarEjecucionFallback();

        String mensaje = circuitBreakerAbierto
                ? "El servicio de la SFC está temporalmente no disponible. " +
                "Su PQR ha sido registrada y será notificada automáticamente cuando el servicio se recupere."
                : "Error al procesar su PQR. Ha sido almacenada para reintento automático.";

        return NotificacionResponse.builder()
                .idPQR(pqrRequest.getId())
                .estado("PENDIENTE")
                .mensaje(mensaje)
                .fechaNotificacion(LocalDateTime.now())
                .tiempoProcesamientoMs(0L)
                .build();
    }

    /**
     * Método SIN protección de Circuit Breaker (para comparación)
     * SOLO PARA DEMOSTRACIÓN - NO USAR EN PRODUCCIÓN
     */
    public NotificacionResponse notificarSinProteccion(PQRRequest pqrRequest) {
        log.warn("⚠ ADVERTENCIA: Notificando PQR {} SIN Circuit Breaker", pqrRequest.getId());

        long startTime = System.currentTimeMillis();

        try {
            validarDatosPQR(pqrRequest);
            String numeroRadicado = simuladorSFC.enviarNotificacion(pqrRequest.getId());

            long duration = System.currentTimeMillis() - startTime;

            return NotificacionResponse.builder()
                    .idPQR(pqrRequest.getId())
                    .estado("EXITOSO")
                    .mensaje("PQR notificada sin protección")
                    .numeroRadicadoSFC(numeroRadicado)
                    .fechaNotificacion(LocalDateTime.now())
                    .tiempoProcesamientoMs(duration)
                    .build();

        } catch (Exception e) {
            long duration = System.currentTimeMillis() - startTime;

            return NotificacionResponse.builder()
                    .idPQR(pqrRequest.getId())
                    .estado("FALLIDO")
                    .mensaje("Error: " + e.getMessage())
                    .fechaNotificacion(LocalDateTime.now())
                    .tiempoProcesamientoMs(duration)
                    .build();
        }
    }

    private void validarDatosPQR(PQRRequest pqr) {
        if (pqr.getNumeroAfiliado() == null || pqr.getNumeroAfiliado().isEmpty()) {
            throw new DatoInvalidoException("Número de afiliado es requerido");
        }
        if (pqr.getDescripcion() == null || pqr.getDescripcion().isEmpty()) {
            throw new DatoInvalidoException("Descripción de la PQR es requerida");
        }
    }
}