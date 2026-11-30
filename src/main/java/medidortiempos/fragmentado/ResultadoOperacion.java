package medidortiempos.fragmentado;

import org.bson.Document;

/**
 * Resultado de ejecutar una operación (find/update), para poder
 * comparar modo centralizado vs. fragmentado (fase 6, parte 4, punto 6).
 */
public record ResultadoOperacion(Document documento, byte[] imagenDescargada) {

    public static ResultadoOperacion vacio() {
        return new ResultadoOperacion(null, null);
    }
}
