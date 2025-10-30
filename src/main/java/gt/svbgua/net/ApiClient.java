package gt.svbgua.net;

import com.google.gson.*;
import okhttp3.*;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

public class ApiClient {
    private final OkHttpClient http = new OkHttpClient();
    private final Gson gson = new GsonBuilder()
            .setDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'")
            .create();
    private final String base;

    public ApiClient(String base) {
        this.base = base;
    }

    private Request.Builder baseRequest(String path, AuthSession session) {
        Request.Builder b = new Request.Builder().url(base + path);
        if (session != null && session.getToken() != null) {
            b.addHeader("Authorization", "Bearer " + session.getToken());
        }
        return b;
    }

    private JsonObject handleResponse(Response r) throws IOException {
        String s = r.body() != null ? r.body().string() : "";
        if (!r.isSuccessful()) {
            throw new IOException("HTTP " + r.code() + ": " + s);
        }
        return s.isEmpty() ? new JsonObject() : JsonParser.parseString(s).getAsJsonObject();
    }

    private JsonArray handleArrayResponse(Response r) throws IOException {
        String s = r.body() != null ? r.body().string() : "";
        if (!r.isSuccessful()) {
            throw new IOException("HTTP " + r.code() + ": " + s);
        }
        return s.isEmpty() ? new JsonArray() : JsonParser.parseString(s).getAsJsonArray();
    }

    // ========= MÉTODOS BÁSICOS =========

    public JsonObject postJson(String path, JsonObject body, AuthSession session) throws IOException {
        RequestBody rb = RequestBody.create(gson.toJson(body), MediaType.parse("application/json"));
        Request req = baseRequest(path, session).post(rb).build();
        try (Response r = http.newCall(req).execute()) {
            return handleResponse(r);
        }
    }

    public JsonObject putJson(String path, JsonObject body, AuthSession session) throws IOException {
        RequestBody rb = RequestBody.create(gson.toJson(body), MediaType.parse("application/json"));
        Request req = baseRequest(path, session).put(rb).build();
        try (Response r = http.newCall(req).execute()) {
            return handleResponse(r);
        }
    }

    public JsonObject patchJson(String path, JsonObject body, AuthSession session) throws IOException {
        RequestBody rb = RequestBody.create(gson.toJson(body), MediaType.parse("application/json"));
        Request req = baseRequest(path, session)
                .method("PATCH", rb)
                .build();
        try (Response r = http.newCall(req).execute()) {
            return handleResponse(r);
        }
    }

    public JsonArray getArray(String path, AuthSession session) throws IOException {
        Request req = baseRequest(path, session).get().build();
        try (Response r = http.newCall(req).execute()) {
            return handleArrayResponse(r);
        }
    }

    public JsonObject getObject(String path, AuthSession session) throws IOException {
        Request req = baseRequest(path, session).get().build();
        try (Response r = http.newCall(req).execute()) {
            return handleResponse(r);
        }
    }

    public JsonObject deleteJson(String path, AuthSession session) throws IOException {
        Request req = baseRequest(path, session).delete().build();
        try (Response r = http.newCall(req).execute()) {
            return handleResponse(r);
        }
    }

    // ========= LOGIN =========

    public void login(String user, String pass, AuthSession session) throws IOException {
        JsonObject body = new JsonObject();
        body.addProperty("nombre_usuario", user);
        body.addProperty("contrasena", pass);

        JsonObject res = postJson("/api/usuarios/login/", body, null);
        session.setToken(res.get("token").getAsString());
        session.setIdUsuario(res.get("id_usuario").getAsInt());
        session.setNombreUsuario(res.get("nombre_usuario").getAsString());
        session.setNombreCompleto(res.get("nombre_completo").getAsString());
        session.setRol(res.get("rol").getAsString());
    }

    // ========= ENDPOINTS =========

    public JsonArray listarUsuarios(AuthSession s) throws IOException {
        return getArray("/api/usuarios/", s);
    }

    public JsonArray listarPartidos(AuthSession s) throws IOException {
        return getArray("/api/partidos/", s);
    }

    public JsonArray listarLocalidades(AuthSession s) throws IOException {
        return getArray("/api/localidades/", s);
    }

    public JsonArray listarVentas(AuthSession s) throws IOException {
        return getArray("/api/ventas/", s);
    }

    public JsonArray listarEstadios(AuthSession s) throws IOException {
        return getArray("/api/estadios/", s);
    }

    // ========= CRUD =========

    public JsonObject crearUsuario(AuthSession s, Map<String, Object> data) throws IOException {
        JsonObject body = JsonParser.parseString(new Gson().toJson(data)).getAsJsonObject();
        return postJson("/api/usuarios/create/", body, s);
    }

    public JsonObject crearPartido(AuthSession s, Map<String, Object> data) throws IOException {
        JsonObject body = JsonParser.parseString(new Gson().toJson(data)).getAsJsonObject();
        return postJson("/api/partidos/create/", body, s);
    }

    public JsonObject crearLocalidad(AuthSession s, Map<String, Object> data) throws IOException {
        JsonObject body = JsonParser.parseString(new Gson().toJson(data)).getAsJsonObject();
        return postJson("/api/localidades/create/", body, s);
    }

    public JsonObject crearInventario(AuthSession s, Map<String, Object> data) throws IOException {
        JsonObject body = JsonParser.parseString(new Gson().toJson(data)).getAsJsonObject();
        return postJson("/api/inventario_boletos/create/", body, s);
    }

public int crearVenta(AuthSession s, int idUsuario, double total, int cantidadBoletos) throws IOException {
    JsonObject body = new JsonObject();
    body.addProperty("id_usuario", idUsuario);
    body.addProperty("total_venta", total);
    body.addProperty("cantidad", cantidadBoletos); // ← nuevo

    JsonObject res = postJson("/api/ventas/create/", body, s);
    return res.get("id_venta").getAsInt();
}

    public JsonObject crearDetalleVenta(AuthSession s, int idVenta, int idPartido, int idLocalidad,
                                        int cantidad, double precioUnit, String numeroFactura) throws IOException {
        double total = cantidad * precioUnit;
        JsonObject body = new JsonObject();
        body.addProperty("id_venta", idVenta);
        body.addProperty("id_partido", idPartido);
        body.addProperty("id_localidad", idLocalidad);
        body.addProperty("precio_unitario", precioUnit);
        body.addProperty("precio_total", total);
        body.addProperty("numero_factura", numeroFactura);
        return postJson("/api/detalle_ventas/create/", body, s);
    }

    public JsonObject actualizarPartido(AuthSession s, int idPartido, Map<String, Object> data) throws IOException {
        JsonObject body = JsonParser.parseString(new Gson().toJson(data)).getAsJsonObject();
        return putJson("/api/partidos/update/" + idPartido, body, s);
    }

    public JsonObject actualizarInventario(AuthSession s, int idInventario, Map<String, Object> data) throws IOException {
        JsonObject body = JsonParser.parseString(new Gson().toJson(data)).getAsJsonObject();
        return putJson("/api/inventario_boletos/update/" + idInventario, body, s);
    }

    public JsonObject actualizarLocalidad(AuthSession s, int idLocalidad, Map<String, Object> data) throws IOException {
        JsonObject body = JsonParser.parseString(new Gson().toJson(data)).getAsJsonObject();
        return putJson("/api/localidades/update/" + idLocalidad, body, s);
    }

    // ========= GET por ID =========

    public JsonObject getLocalidad(int id, AuthSession s) throws IOException {
        return getObject("/api/localidades/" + id, s);
    }

    public JsonObject getPartido(int id, AuthSession s) throws IOException {
        return getObject("/api/partidos/" + id, s);
    }

    // ========= INVENTARIO =========

    public JsonArray inventarioPorPartido(int idPartido, AuthSession s) throws IOException {
        return getArray("/api/inventario_boletos?id_partido=" + idPartido, s);
    }

    public JsonObject inventarioPorPartidoYLocalidad(int idPartido, int idLocalidad, AuthSession s) throws IOException {
        return getObject("/api/inventario_boletos/partido/" + idPartido + "/localidad/" + idLocalidad, s);
    }

    // ========= DESCONTAR INVENTARIO =========

    public JsonObject descontarInventario(AuthSession s, int idPartido, int idLocalidad, int cantidad) throws IOException {
        JsonObject body = new JsonObject();
        body.addProperty("id_partido", idPartido);
        body.addProperty("id_localidad", idLocalidad);
        body.addProperty("cantidad", cantidad);

        // Llama al endpoint PUT
        return putJson("/api/inventario_boletos/descontar", body, s);
    }
    
public JsonArray listarDetalleVentasPorVenta(AuthSession s, int idVenta) throws IOException {
    return getArray("/api/detalle_ventas?id_venta=" + idVenta, s);
}

    // ===== ELIMINAR =====
    public JsonObject eliminarUsuario(AuthSession s, int idUsuario)     throws IOException { return deleteJson("/api/usuarios/delete/"   + idUsuario,  s); }  // DELETE /api/usuarios/delete/{id}
    public JsonObject eliminarPartido(AuthSession s, int idPartido)     throws IOException { return deleteJson("/api/partidos/delete/"   + idPartido,  s); }
    public JsonObject eliminarLocalidad(AuthSession s, int idLocalidad) throws IOException { return deleteJson("/api/localidades/delete/" + idLocalidad, s); } // DELETE /api/localidades/delete/{id}
    public JsonObject eliminarEstadio(AuthSession s, int idEstadio)     throws IOException { return deleteJson("/api/estadios/delete/"   + idEstadio,  s); }  // DELETE /api/estadios/delete/{id}

    public JsonObject actualizarUsuario(AuthSession s, int idPartido, Map<String, Object> data) throws IOException {
        JsonObject body = JsonParser.parseString(new Gson().toJson(data)).getAsJsonObject();
        return putJson("/api/usuarios/update/" + idPartido, body, s);
    }



}
