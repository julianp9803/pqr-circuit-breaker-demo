package com.fondopensiones.pqr;

import com.fondopensiones.pqr.service.ColaReintentosService;
import com.fondopensiones.pqr.service.MetricasService;
import com.fondopensiones.pqr.service.SimuladorServicioSFC;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ApplicationContext;

@SpringBootApplication
public class PQRCircuitBreakerApplication {
    public static void main(String[] args) {
        ApplicationContext context = SpringApplication.run(PQRCircuitBreakerApplication.class, args);

        // DIAGNÓSTICO: Verificar que los beans existan
        System.out.println("\n=== VERIFICANDO BEANS ===");
        try {
            ColaReintentosService cola = context.getBean(ColaReintentosService.class);
            System.out.println("✓ ColaReintentosService encontrado: " + cola);
        } catch (Exception e) {
            System.out.println("✗ ColaReintentosService NO encontrado: " + e.getMessage());
        }

        try {
            MetricasService metricas = context.getBean(MetricasService.class);
            System.out.println("✓ MetricasService encontrado: " + metricas);
        } catch (Exception e) {
            System.out.println("✗ MetricasService NO encontrado: " + e.getMessage());
        }

        try {
            SimuladorServicioSFC simulador = context.getBean(SimuladorServicioSFC.class);
            System.out.println("✓ SimuladorServicioSFC encontrado: " + simulador);
        } catch (Exception e) {
            System.out.println("✗ SimuladorServicioSFC NO encontrado: " + e.getMessage());
        }
        System.out.println("=========================\n");

        System.out.println("\n╔════════════════════════════════════════════════════════╗");
        System.out.println("║  PQR Circuit Breaker Demo - INICIADO                  ║");
        System.out.println("║  URL: http://localhost:8080                            ║");
        System.out.println("╚════════════════════════════════════════════════════════╝\n");
    }
}