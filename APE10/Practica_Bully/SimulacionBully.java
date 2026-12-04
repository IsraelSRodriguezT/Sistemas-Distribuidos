import java.util.ArrayList;
import java.util.List;

class Proceso {
    int id;
    boolean activo = true, esCoordinador = false;
    static List<String> registroMensajes = new ArrayList<>();
    static boolean mostrarLogs = true;

    Proceso(int id) { this.id = id; }

    void enviarMensaje(Proceso destino, String tipo) {
        if (!activo) return;
        String log = "P" + id + " envía [" + tipo + "] -> P" + destino.id;
        registroMensajes.add(log);
        if (mostrarLogs) System.out.println(log);
    }

    void iniciarEleccion(List<Proceso> procesos) {
        if (!activo) return;
        if (mostrarLogs) System.out.println("\n--- P" + id + " inicia elección ---");
        Proceso mayorActivo = null;

        for (Proceso p : procesos) {
            if (p.id > id) {
                enviarMensaje(p, "ELECTION");
                if (p.activo) {
                    p.enviarMensaje(this, "OK");
                    mayorActivo = p;
                } else if (mostrarLogs) {
                    System.out.println("   (P" + p.id + " no responde - INACTIVO)");
                }
            }
        }

        if (mayorActivo != null) {
            mayorActivo.iniciarEleccion(procesos);
        } else {
            esCoordinador = true;
            if (mostrarLogs) System.out.println("\n>>> P" + id + " se proclama COORDINATOR <<<");
            for (Proceso p : procesos) {
                if (p.id != id && p.activo) enviarMensaje(p, "COORDINATOR");
            }
        }
    }
}

public class SimulacionBully {
    static void simular(int n, boolean detalle) {
        Proceso.registroMensajes.clear();
        Proceso.mostrarLogs = detalle;

        // Fase 2: Implementación básica
        List<Proceso> procesos = new ArrayList<>();
        for (int i = 1; i <= n; i++) procesos.add(new Proceso(i));
        Proceso coordInicial = procesos.get(n - 1);
        coordInicial.esCoordinador = true;
        if (detalle) {
            System.out.println("=== FASE 2: Estado Inicial (N=" + n + ") ===");
            System.out.println("Procesos creados: P1..P" + n + " | Coordinador inicial: P" + coordInicial.id);
        }

        // Fase 3: Simulación de falla del coordinador
        coordInicial.activo = false;
        coordInicial.esCoordinador = false;
        Proceso detector = procesos.get(1); // P2
        if (detalle) {
            System.out.println("\n=== FASE 3: Simulación de Falla ===");
            System.out.println("1. Coordinador P" + coordInicial.id + " desactivado.");
            System.out.println("2. P" + detector.id + " detecta la falla y ejecuta elección:");
        }

        long inicio = System.nanoTime();
        detector.iniciarEleccion(procesos);
        double tiempoMs = (System.nanoTime() - inicio) / 1_000_000.0;
        if (detalle) {
            System.out.println("\n--- Registro completo de mensajes intercambiados ---");
            for (int i = 0; i < Proceso.registroMensajes.size(); i++) {
                System.out.println((i + 1) + ". " + Proceso.registroMensajes.get(i));
            }
        }

        // Fase 4: Análisis de resultados
        int nuevoLider = procesos.stream().filter(p -> p.esCoordinador).findFirst().get().id;
        int totalMensajes = Proceso.registroMensajes.size();
        if (detalle) {
            System.out.println("\n=== FASE 4: Análisis de Resultados (Caso Base) ===");
            System.out.println("1. Total de mensajes generados: " + totalMensajes);
            System.out.println("2. Nuevo coordinador elegido: P" + nuevoLider);
            System.out.printf("3. Tiempo de convergencia: %.4f ms%n", tiempoMs);
        } else {
            System.out.printf("N=%-3d | Nuevo Líder: P%-3d | Mensajes: %-3d | Tiempo: %.4f ms%n",
                    n, nuevoLider, totalMensajes, tiempoMs);
        }
    }

    public static void main(String[] args) {
        // Ejecución completa (Partes 2, 3 y 4 para N=5)
        simular(5, true);

        // Fase 4: Comparación con diferentes números de procesos.
        System.out.println("\n=== FASE 4 (Punto 4): Comparación con diferentes N ===");
        for (int n : new int[]{5, 10, 20, 50}) {
            simular(n, false);
        }
    }
}