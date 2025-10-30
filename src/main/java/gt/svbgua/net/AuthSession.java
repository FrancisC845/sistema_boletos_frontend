package gt.svbgua.net;

public class AuthSession {
    private String token;
    private int idUsuario;
    private String nombreUsuario;
    private String nombreCompleto;
    private String rol; 

    public boolean isAuthenticated() { return token != null && !token.isEmpty(); }

    public String getToken() { return token; }
    public void setToken(String token) { this.token = token; }

    public int getIdUsuario() { return idUsuario; }
    public void setIdUsuario(int idUsuario) { this.idUsuario = idUsuario; }

    public String getNombreUsuario() { return nombreUsuario; }
    public void setNombreUsuario(String nombreUsuario) { this.nombreUsuario = nombreUsuario; }

    public String getNombreCompleto() { return nombreCompleto; }
    public void setNombreCompleto(String nombreCompleto) { this.nombreCompleto = nombreCompleto; }

    public String getRol() { return rol; }
    public void setRol(String rol) { this.rol = rol; }
}
