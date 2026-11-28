package medidortiempos.fragmentado;

import org.bson.Document;

/**
 * Una línea de operations.jsonl (formato de SimulQUERY v5 /
 * {@code GeneradorV5}): {@code seq, site, ip, type, filter, projection
 * | update | document, measure}.
 */
public class OperacionJsonl {

    public final int seq;
    public final String site;
    public final String ip;
    public final String type; // find | update | delete | insert
    public final Document filter; // find/update/delete
    public final Document projection; // find
    public final Document update; // update: {"$set": {...}}
    public final boolean measure;

    public OperacionJsonl(Document d) {
        this.seq = d.getInteger("seq");
        this.site = d.getString("site");
        this.ip = d.getString("ip");
        this.type = d.getString("type");
        this.filter = (Document) d.get("filter");
        this.projection = (Document) d.get("projection");
        this.update = (Document) d.get("update");
        this.measure = Boolean.TRUE.equals(d.getBoolean("measure"));
    }

    /** _id del filtro (todas las operaciones de SimulQUERY v5 filtran por {_id: valor}). */
    public Object idFiltro() {
        return filter == null ? null : filter.get("_id");
    }

    /** Nombres de atributos proyectados (find) o del $set (update). */
    public java.util.List<String> atributosRelevantes() {
        Document origen = "find".equals(type) ? projection
                : ((Document) update.get("$set"));
        if (origen == null) {
            return java.util.List.of();
        }
        return new java.util.ArrayList<>(origen.keySet());
    }

    /** Coincide con el sitio local si coincide el nombre o la IP (con o sin puerto). */
    public boolean esDelSitio(String sitioLocal) {
        if (sitioLocal.equalsIgnoreCase(site)) {
            return true;
        }
        String ipSinPuerto = ip.contains(":") ? ip.substring(0, ip.indexOf(':')) : ip;
        return sitioLocal.equals(ip) || sitioLocal.equals(ipSinPuerto);
    }
}
