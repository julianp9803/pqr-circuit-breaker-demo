package com.fondopensiones.pqr.service;

import com.fondopensiones.pqr.model.PQRRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Servicio para gestionar la cola de reintentos
 * Almacena PQRs que no pudieron ser notificadas para procesamiento posterior
 */
@Service
@Slf4j
public class ColaReintentosService {

    private final Queue<PQRRequest> colaReintentos = new ConcurrentLinkedQueue<>();

    public void agregarPQR(PQRRequest pqr) {
        colaReintentos.offer(pqr);
        log.info("PQR {} agregada a cola de reintentos. Tamaño de cola: {}",
                pqr.getId(),
                colaReintentos.size());
    }

    public PQRRequest obtenerSiguiente() {
        return colaReintentos.poll();
    }

    public int tamanoCola() {
        return colaReintentos.size();
    }

    public boolean estaVacia() {
        return colaReintentos.isEmpty();
    }

    public List<PQRRequest> obtenerTodas() {
        return new ArrayList<>(colaReintentos);
    }

    public void limpiar() {
        colaReintentos.clear();
        log.info("Cola de reintentos limpiada");
    }
}
