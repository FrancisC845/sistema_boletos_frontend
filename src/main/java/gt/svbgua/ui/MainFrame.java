package gt.svbgua.ui;

import gt.svbgua.net.ApiClient;
import gt.svbgua.net.AuthSession;
import gt.svbgua.ui.panels.administracion.Panel_Admin;
import gt.svbgua.ui.panels.AvailabilityPanel;
import gt.svbgua.ui.panels.HistoryPanel;
import gt.svbgua.ui.panels.ventas.SalesPanel;

import javax.swing.*;
import java.awt.*;

public class MainFrame extends JFrame {

    public MainFrame(ApiClient api, AuthSession session) {
        super("SVB-GUA | Venta de Boletos (Guatemala)");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1100, 720);
        setLocationRelativeTo(null);

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Ventas", new SalesPanel(api, session));
        tabs.addTab("Disponibilidad", new AvailabilityPanel(api, session));
        tabs.addTab("Historial", new HistoryPanel(api, session));

        if ("administrador".equalsIgnoreCase(session.getRol())) {
            tabs.addTab("Administración", new Panel_Admin(api, session, true));
        }

        getContentPane().setBackground(new Color(0xF5F6F8));
        add(buildHeader(session), BorderLayout.NORTH);
        add(tabs, BorderLayout.CENTER);
    }

    private JPanel buildHeader(AuthSession s) {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(new Color(0x1D4ED8)); 
        JLabel l = new JLabel("   SVB-GUA | Selección Nacional de Guatemala");
        l.setForeground(Color.WHITE);
        l.setFont(l.getFont().deriveFont(Font.BOLD, 16f));

        String rol = s.getRol() == null ? "desconocido" : s.getRol();
        String nombre = s.getNombreCompleto() == null ? s.getNombreUsuario() : s.getNombreCompleto();

        JLabel r = new JLabel("Usuario: " + (nombre != null ? nombre : "") + "  (" + rol + ")  ");
        r.setForeground(Color.WHITE);

        p.add(l, BorderLayout.WEST);
        p.add(r, BorderLayout.EAST);
        return p;
    }
    
    
    
}
