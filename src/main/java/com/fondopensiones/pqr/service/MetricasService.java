package com.fondopensiones.pqr.service;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Servicio para recopilar métricas del sistema
 */
@Service
@Slf4j
@Getter
public class MetricasService {

    private final AtomicInteger llamadasExitosas = new AtomicInteger(0);
    private final AtomicInteger llamadasFallidas = new AtomicInteger(0);
    private final AtomicInteger ejecucionesFallback = new AtomicInteger(0);
    private final AtomicLong tiempoTotalRespuesta = new AtomicLong(0);

    public void registrarLlamadaExitosa(long duracionMs) {
        llamadasExitosas.incrementAndGet();
        tiempoTotalRespuesta.addAndGet(duracionMs);
        log.debug("Llamada exitosa registrada. Duración: {}ms", duracionMs);
    }

    public void registrarLlamadaFallida(long duracionMs) {
        llamadasFallidas.incrementAndGet();
        tiempoTotalRespuesta.addAndGet(duracionMs);
        log.debug("Llamada fallida registrada. Duración: {}ms", duracionMs);
    }

    public void registrarEjecucionFallback() {
        ejecucionesFallback.incrementAndGet();
        log.debug("Ejecución de fallback registrada");
    }

    public double obtenerTiempoPromedioRespuesta() {
        int totalLlamadas = llamadasExitosas.get() + llamadasFallidas.get();
        if (totalLlamadas == 0) return 0;
        return (double) tiempoTotalRespuesta.get() / totalLlamadas;
    }

    public double obtenerTasaExito() {
        int total = llamadasExitosas.get() + llamadasFallidas.get();
        if (total == 0) return 0;
        return (double) llamadasExitosas.get() / total * 100;
    }

    public int obtenerTotalLlamadas() {
        return llamadasExitosas.get() + llamadasFallidas.get();
    }

    public void resetear() {
        llamadasExitosas.set(0);
        llamadasFallidas.set(0);
        ejecucionesFallback.set(0);
        tiempoTotalRespuesta.set(0);
        log.info("Métricas reseteadas");
    }
}