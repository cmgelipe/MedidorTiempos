package medidortiempos.fragmentado;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Escribe el CSV de tiempos: una fila por operación medida
 * ({@code modo,sitio,repeticion,seq,tipo,nanosegundos}) y una fila de
 * total por repetición (fase 6, parte 4, punto 5). Nunca escribe la
 * repetición 0 (calentamiento): el llamador no debe pedírselo.
 */
public class RegistroCsv implements AutoCloseable {

    private final BufferedWriter out;

    public RegistroCsv(Path ruta) throws IOException {
        this.out = Files.newBufferedWriter(ruta);
        out.write("modo,sitio,repeticion,seq,tipo,nanosegundos");
        out.newLine();
    }

    public void fila(String modo, String sitio, int repeticion, int seq, String tipo, long nanosegundos) throws IOException {
        out.write(modo + "," + sitio + "," + repeticion + "," + seq + "," + tipo + "," + nanosegundos);
        out.newLine();
    }

    public void filaTotal(String modo, String sitio, int repeticion, long nanosegundosTotal) throws IOException {
        fila(modo, sitio, repeticion, -1, "total", nanosegundosTotal);
    }

    @Override
    public void close() throws IOException {
        out.close();
    }
}
