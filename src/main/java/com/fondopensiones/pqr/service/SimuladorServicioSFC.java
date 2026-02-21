package com.fondopensiones.pqr.service;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Random;
import java.util.UUID;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * SIMULADOR LOCAL DEL SERVICIO DE LA SFC
 * <p>
 * Este servicio simula el comportamiento del servicio externo de la SFC
 * sin necesidad de conectarse a ninguna URL externa.
 * <p>
 * Modos de operación:
 * - NORMAL: Respuestas exitosas (200-300ms de latencia simulada)
 * - LENTO: Respuestas lentas pero exitosas (2000-3000ms)
 * - FALLA: Simula fallos del servicio (lanza excepciones)
 * - INTERMITENTE: Alterna entre éxito y fallo (50% cada uno)
 * - TIMEOUT: Simula timeouts (5000ms + excepción)
 */
@Service
@Slf4j
public class SimuladorServicioSFC {

    @Getter
    public enum ModoSimulacion {
        NORMAL("Funcionamiento normal del servicio SFC"),
        LENTO("Servicio lento pero funcional"),
        FALLA("Servicio completamente caído"),
        INTERMITENTE("Fallas intermitentes (50% éxito, 50% fallo)"),
        TIMEOUT("Timeouts continuos");

        private final String descripcion;

        ModoSimulacion(String descripcion) {
            this.descripcion = descripcion;
        }
    }

    private ModoSimulacion modoActual = ModoSimulacion.NORMAL;
    private final Random random = new Random();
    private final AtomicInteger contadorLlamadas = new AtomicInteger(0);

    /**
     * Simula el envío de notificación a la SFC
     *
     * @param idPQR ID de la PQR a notificar
     * @return Número de radicado generado por la SFC
     * @throws RuntimeException si el servicio está en modo FALLA
     * @throws TimeoutException si el servicio está en modo TIMEOUT
     */
    public String enviarNotificacion(String idPQR) throws Exception {
        int numeroLlamada = contadorLlamadas.incrementAndGet();
        log.debug("Llamada #{} al servicio SFC simulado. Modo: {}", numeroLlamada, modoActual);

        switch (modoActual) {
            case NORMAL:
                return simularRespuestaNormal(idPQR);

            case LENTO:
                return simularRespuestaLenta(idPQR);

            case FALLA:
                simularFalla();
                break;

            case INTERMITENTE:
                return simularRespuestaIntermitente(idPQR, numeroLlamada);

            case TIMEOUT:
                simularTimeout();
                break;
        }

        // No debería llegar aquí
        throw new RuntimeException("Modo de simulación no manejado");
    }

    private String simularRespuestaNormal(String idPQR) throws InterruptedException {
        // Latencia normal: 200-300ms
        int latencia = 200 + random.nextInt(100);
        Thread.sleep(latencia);

        String radicado = generarNumeroRadicado();
        log.info("✓ Notificación exitosa para PQR {}. Radicado SFC: {}. Latencia: {}ms",
                idPQR, radicado, latencia);

        return radicado;
    }

    private String simularRespuestaLenta(String idPQR) throws InterruptedException {
        // Latencia alta: 2000-3000ms
        int latencia = 2000 + random.nextInt(1000);
        Thread.sleep(latencia);

        String radicado = generarNumeroRadicado();
        log.warn("⚠ Notificación lenta para PQR {}. Radicado SFC: {}. Latencia: {}ms",
                idPQR, radicado, latencia);

        return radicado;
    }

    private void simularFalla() {
        log.error("✗ Servicio SFC no disponible - Simulando falla");
        throw new RuntimeException("Error de conexión con servicio SFC: Connection refused");
    }

    private String simularRespuestaIntermitente(String idPQR, int numeroLlamada) throws Exception {
        // Alterna entre éxito y fallo
        if (numeroLlamada % 2 == 0) {
            log.error("✗ Falla intermitente en llamada #{}", numeroLlamada);
            throw new RuntimeException("Error intermitente del servicio SFC");
        } else {
            return simularRespuestaNormal(idPQR);
        }
    }

    private void simularTimeout() throws Exception {
        // Simula un timeout esperando 5 segundos y luego lanzando excepción
        log.error("✗ Simulando timeout del servicio SFC (5000ms)");
        Thread.sleep(5000);
        throw new TimeoutException("Timeout al conectar con servicio SFC");
    }

    private String generarNumeroRadicado() {
        return "SFC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    /**
     * Cambia el modo de simulación del servicio
     */
    public void cambiarModo(ModoSimulacion nuevoModo) {
        ModoSimulacion modoAnterior = this.modoActual;
        this.modoActual = nuevoModo;
        log.info("Modo de simulación cambiado: {} → {}", modoAnterior, nuevoModo);
    }

    public ModoSimulacion obtenerModoActual() {
        return modoActual;
    }

    public void resetearContador() {
        contadorLlamadas.set(0);
    }
}

// =============================================================================