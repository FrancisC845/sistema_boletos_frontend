package gt.svbgua.ui.panels.administracion;

import gt.svbgua.net.ApiClient;
import gt.svbgua.net.AuthSession;

import javax.swing.*;
import java.awt.*;

public class Panel_Admin extends JPanel {
    private final ApiClient api;
    private final AuthSession session;
    private final boolean isAdmin;

    public Panel_Admin(ApiClient api, AuthSession session, boolean isAdmin) {
        this.api = api;
        this.session = session;
        this.isAdmin = isAdmin;

        setLayout(new BorderLayout(10,10));
        setBorder(BorderFactory.createEmptyBorder(12,12,12,12));

        JTabbedPane inner = new JTabbedPane();
        inner.addTab("Usuarios", new Panel_Usuarios(api, session, isAdmin));
        inner.addTab("Partidos", new Panel_Partidos(api, session, isAdmin));
        inner.addTab("Estadios", new Panel_Estadios(api, session, isAdmin));

        add(inner, BorderLayout.CENTER);
    }
}
