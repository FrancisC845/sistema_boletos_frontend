package gt.svbgua.report;

import com.google.gson.*;
import gt.svbgua.net.ApiClient;
import gt.svbgua.net.AuthSession;
import java.util.*;

public class VentasReportAdapter {

    public static List<Map<String, Object>> cargarVentasParaReporte(ApiClient api, AuthSession session) throws Exception {
        JsonArray arr = api.listarVentas(session);

        List<Map<String, Object>> filas = new ArrayList<>();
        for (JsonElement el : arr) {
            JsonObject o = el.getAsJsonObject();
            Map<String, Object> row = new HashMap<>();
            row.put("id_venta",    o.get("id_venta").getAsInt());
            row.put("id_usuario",  o.get("id_usuario").getAsInt());
            row.put("fecha_venta", o.get("fecha_venta").getAsString());    
            row.put("total_venta", o.get("total_venta").getAsDouble()); 
            row.put("cantidad",   o.get("cantidad").getAsInt());
            row.put("createdAt",   o.get("createdAt").getAsString());
            row.put("updatedAt",   o.get("updatedAt").getAsString());
            
            
            filas.add(row);
        }
        return filas;
    }
}