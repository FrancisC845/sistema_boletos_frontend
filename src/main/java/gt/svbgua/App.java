package gt.svbgua;

import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;
import gt.svbgua.net.ApiClient;
import gt.svbgua.net.AuthSession;
import gt.svbgua.ui.LoginDialog;

import javax.swing.*;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

public class App {

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            setupLookAndFeel();

            String baseUrl = "https://sistema-boletos-backend-vifd.onrender.com";
            try (InputStream in = App.class.getResourceAsStream("/config.properties")) {
                if (in != null) {
                    Properties props = new Properties();
                    props.load(in);
                    baseUrl = props.getProperty("api.baseUrl", baseUrl);
                }
            } catch (IOException ignored) {}

            ApiClient api = new ApiClient(baseUrl);
            AuthSession session = new AuthSession();

            LoginDialog login = new LoginDialog(api, session);
            login.setVisible(true);
        });
    }

    private static void setupLookAndFeel() {
        try {
            FlatLightLaf.setup();
            UIManager.put("defaultFont", new java.awt.Font("Segoe UI", java.awt.Font.PLAIN, 14));
            UIManager.put("Component.arc", 14);
            UIManager.put("Button.arc", 18);
            UIManager.put("TextComponent.arc", 14);
        } catch (Throwable t) {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {}
            FlatLaf.updateUI();
        }
    }
}
